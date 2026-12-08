package net.dev4any1.jct.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

/**
 * The one test every transport module runs: a correctness check across payload sizes, then the
 * benchmark for each configured payload size, whose results feed the HTML report.
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public abstract class AbstractTransportTest<S extends Transport.Server> {

	/** Payload sizes for the correctness check. */
	protected static final int[] ECHO_SIZES = { 1, 7, 64, 1500, 4096, 65_536 };

	protected abstract Transport<S> transport();

	@Test
	@Order(1)
	void echoesPayloadsOfAllSizes() throws Exception {
		Transport<S> t = transport();
		try (S server = t.startServer(); Transport.Client client = t.connect(server)) {
			for (int size : ECHO_SIZES) {
				for (int i = 0; i < 3; i++) {
					byte[] payload = Benchmark.payload(size, size * 31L + i);
					assertArrayEquals(payload, client.call(payload), t.name() + " echo of " + size + " bytes");
				}
			}
		}
	}

	@Test
	@Order(2)
	void benchmark() throws Exception {
		Transport<S> t = transport();
		Benchmark.Config cfg = Benchmark.Config.fromSystemProperties();
		Benchmark.warmupAll(t, cfg);
		for (int size : cfg.payloads()) {
			Benchmark.Result r = Benchmark.run(t, size, cfg);
			Benchmark.write(r);
			System.out.println("[JCT] " + Benchmark.summary(r));
		}
	}
}
