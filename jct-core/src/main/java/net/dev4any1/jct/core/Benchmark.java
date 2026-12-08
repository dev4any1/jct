package net.dev4any1.jct.core;

import java.io.IOException;
import java.io.Writer;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Drives one {@link Transport} the same way for every module.
 *
 * <ol>
 * <li><b>Latency</b>: one client, strictly sequential round trips. After {@code warmup} calls,
 * {@code iterations} calls are each timed with {@link System#nanoTime()}.</li>
 * <li><b>Throughput</b>: {@code clients} concurrent clients, each with its own connection, each
 * doing {@code warmup/clients} warm-up and {@code iterations} timed calls. Throughput is total
 * calls divided by wall-clock time.</li>
 * </ol>
 * Every reply is checked byte for byte; each request carries its sequence number in its first
 * bytes, so a stale or crossed reply fails the run.
 */
public final class Benchmark {

	/** Latency percentiles recorded for the percentile chart. */
	public static final double[] PERCENTILES = { 0, 10, 20, 30, 40, 50, 60, 70, 75, 80, 85, 90, 95, 97.5, 99, 99.5,
			99.9, 99.95, 99.99, 100 };

	public record Config(int warmup, int iterations, int clients, int[] payloads, Path resultsDir) {
		public static Config fromSystemProperties() {
			int[] payloads = Arrays.stream(System.getProperty("jct.payloads", "64,4096").split(","))
					.map(String::trim).filter(s -> !s.isEmpty()).mapToInt(Integer::parseInt).toArray();
			return new Config(Integer.getInteger("jct.warmup", 10_000), Integer.getInteger("jct.iterations", 20_000),
					Integer.getInteger("jct.clients", 4), payloads,
					Path.of(System.getProperty("jct.results.dir", "target/jct-results")));
		}
	}

	public record Result(String id, String name, String description, int payload, Config config,
			long[] sortedLatenciesNs, long latencyElapsedNs, long throughputCalls, long throughputElapsedNs,
			long[] sortedConcurrentLatenciesNs) {

		public double latencyThroughput() {
			return sortedLatenciesNs.length * 1e9 / latencyElapsedNs;
		}

		public double concurrentThroughput() {
			return throughputCalls * 1e9 / throughputElapsedNs;
		}

		public double meanNs() {
			return Arrays.stream(sortedLatenciesNs).average().orElse(0);
		}
	}

	private Benchmark() {
	}

	public static <S extends Transport.Server> Result run(Transport<S> transport, int payloadSize, Config cfg)
			throws Exception {
		try (S server = transport.startServer()) {
			long[] latencies;
			long latencyElapsed;
			try (Transport.Client client = transport.connect(server)) {
				byte[] payload = payload(payloadSize, 1);
				loop(client, payload, cfg.warmup(), null);
				latencies = new long[cfg.iterations()];
				long start = System.nanoTime();
				loop(client, payload, cfg.iterations(), latencies);
				latencyElapsed = System.nanoTime() - start;
			}

			int clients = cfg.clients();
			List<Transport.Client> connections = new ArrayList<>();
			ExecutorService pool = Executors.newFixedThreadPool(clients);
			try {
				for (int c = 0; c < clients; c++) {
					connections.add(transport.connect(server));
				}
				CountDownLatch ready = new CountDownLatch(clients);
				CountDownLatch go = new CountDownLatch(1);
				long[][] perClient = new long[clients][cfg.iterations()];
				List<Future<?>> futures = new ArrayList<>();
				for (int c = 0; c < clients; c++) {
					Transport.Client client = connections.get(c);
					long[] lat = perClient[c];
					byte[] payload = payload(payloadSize, 100 + c);
					futures.add(pool.submit(() -> {
						loop(client, payload, Math.max(1, cfg.warmup() / clients), null);
						ready.countDown();
						go.await();
						loop(client, payload, cfg.iterations(), lat);
						return null;
					}));
				}
				ready.await();
				long start = System.nanoTime();
				go.countDown();
				for (Future<?> f : futures) {
					f.get();
				}
				long elapsed = System.nanoTime() - start;
				long[] all = Arrays.stream(perClient).flatMapToLong(Arrays::stream).toArray();
				Arrays.sort(all);
				Arrays.sort(latencies);
				return new Result(transport.id(), transport.name(), transport.description(), payloadSize, cfg,
						latencies, latencyElapsed, (long) clients * cfg.iterations(), elapsed, all);
			} finally {
				pool.shutdownNow();
				for (Transport.Client c : connections) {
					c.close();
				}
			}
		}
	}

	/**
	 * JIT warm-up over every payload size on a throwaway server, so the first size measured is not
	 * penalised by compilation that later sizes get for free.
	 */
	public static <S extends Transport.Server> void warmupAll(Transport<S> transport, Config cfg) throws Exception {
		try (S server = transport.startServer(); Transport.Client client = transport.connect(server)) {
			for (int size : cfg.payloads()) {
				loop(client, payload(size, 7), cfg.warmup(), null);
			}
		}
	}

	/** Sends {@code count} requests; records per-call latency into {@code latencies} if non-null. */
	private static void loop(Transport.Client client, byte[] payload, int count, long[] latencies) throws Exception {
		ByteBuffer seq = ByteBuffer.wrap(payload);
		for (int i = 0; i < count; i++) {
			if (payload.length >= 4) {
				seq.putInt(0, i);
			}
			long t0 = System.nanoTime();
			byte[] reply = client.call(payload);
			long t1 = System.nanoTime();
			if (latencies != null) {
				latencies[i] = t1 - t0;
			}
			if (!Arrays.equals(payload, reply)) {
				throw new AssertionError("Call " + i + ": reply differs from request (sent " + payload.length
						+ " bytes, got " + (reply == null ? "null" : reply.length + " bytes") + ")");
			}
		}
	}

	public static byte[] payload(int size, long seed) {
		byte[] b = new byte[size];
		new Random(seed).nextBytes(b);
		return b;
	}

	public static long percentile(long[] sorted, double p) {
		if (sorted.length == 0) {
			return 0;
		}
		int idx = (int) Math.ceil(p / 100.0 * sorted.length) - 1;
		return sorted[Math.max(0, Math.min(sorted.length - 1, idx))];
	}

	/** Writes the result as a properties file read by the HTML report. */
	public static Path write(Result r) throws IOException {
		Files.createDirectories(r.config().resultsDir());
		Properties p = new Properties();
		p.setProperty("id", r.id());
		p.setProperty("name", r.name());
		p.setProperty("description", r.description());
		p.setProperty("payload", String.valueOf(r.payload()));
		p.setProperty("warmup", String.valueOf(r.config().warmup()));
		p.setProperty("iterations", String.valueOf(r.config().iterations()));
		p.setProperty("clients", String.valueOf(r.config().clients()));
		p.setProperty("latency.mean.ns", String.valueOf((long) r.meanNs()));
		p.setProperty("latency.throughput", String.valueOf(r.latencyThroughput()));
		StringBuilder pct = new StringBuilder();
		for (double q : PERCENTILES) {
			pct.append(pct.length() == 0 ? "" : ",").append(percentile(r.sortedLatenciesNs(), q));
		}
		p.setProperty("latency.percentiles", pct.toString());
		p.setProperty("concurrent.throughput", String.valueOf(r.concurrentThroughput()));
		p.setProperty("concurrent.p50.ns", String.valueOf(percentile(r.sortedConcurrentLatenciesNs(), 50)));
		p.setProperty("concurrent.p99.ns", String.valueOf(percentile(r.sortedConcurrentLatenciesNs(), 99)));
		p.setProperty("env.java", System.getProperty("java.vm.vendor") + " " + System.getProperty("java.version"));
		p.setProperty("env.os", System.getProperty("os.name") + " " + System.getProperty("os.version") + " ("
				+ System.getProperty("os.arch") + ")");
		p.setProperty("env.cpus", String.valueOf(Runtime.getRuntime().availableProcessors()));
		p.setProperty("timestamp", Instant.now().toString());
		Path file = r.config().resultsDir().resolve(r.id() + "-" + r.payload() + ".properties");
		try (Writer w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
			p.store(w, "JCT benchmark result");
		}
		return file;
	}

	public static String summary(Result r) {
		return String.format(
				"%-28s %6d B | p50 %8.1f us  p99 %8.1f us  p99.9 %8.1f us | 1 client %9.0f msg/s | %d clients %9.0f msg/s",
				r.name(), r.payload(), percentile(r.sortedLatenciesNs(), 50) / 1e3,
				percentile(r.sortedLatenciesNs(), 99) / 1e3, percentile(r.sortedLatenciesNs(), 99.9) / 1e3,
				r.latencyThroughput(), r.config().clients(), r.concurrentThroughput());
	}
}
