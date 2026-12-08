package net.dev4any1.jct.ipc;

import java.io.IOException;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.nio.ByteOrder;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.locks.LockSupport;

import net.dev4any1.jct.core.Transport;

/**
 * Request/reply through a memory-mapped file: one file per client connection, laid out as a
 * request region and a reply region. Each region is {@code [seq:long][len:int] ... [data]}; the
 * writer fills data and length, then publishes {@code seq} with release semantics; the reader
 * spins on {@code seq} with acquire semantics. No syscalls on the hot path.
 *
 * <p>
 * The data plane works across processes (any process can map the same file). The control plane,
 * telling the server about a new channel file, is an in-process call here.
 */
public class SharedMemoryTransport implements Transport<SharedMemoryTransport.Server> {

	static final int CAPACITY = 1 << 20; // max payload per message
	static final int HEADER = 64; // one cache line for seq + len
	static final int REGION = HEADER + CAPACITY;
	static final int REQUEST = 0;
	static final int REPLY = REGION;

	private static final VarHandle LONGS = MethodHandles.byteBufferViewVarHandle(long[].class,
			ByteOrder.nativeOrder());

	@Override
	public String id() {
		return "ipc-shared-mem";
	}

	@Override
	public String name() {
		return "Shared memory (mmap)";
	}

	@Override
	public String description() {
		return "memory-mapped file per connection, acquire/release sequence flags, busy-spin with backoff";
	}

	@Override
	public Server startServer() {
		return new Server();
	}

	@Override
	public Client connect(Server server) throws IOException {
		Channel channel = Channel.create();
		server.attach(channel);
		return new Client(channel);
	}

	/** One mapped file holding a request region and a reply region. */
	static final class Channel {
		final Path file;
		final MappedByteBuffer buf;
		volatile boolean closed;

		private Channel(Path file, MappedByteBuffer buf) {
			this.file = file;
			this.buf = buf;
		}

		static Channel create() throws IOException {
			Path shm = Path.of("/dev/shm");
			Path dir = Files.isDirectory(shm) && Files.isWritable(shm) ? shm
					: Path.of(System.getProperty("java.io.tmpdir"));
			Path file = Files.createTempFile(dir, "jct-shm-", ".bin");
			try (FileChannel fc = FileChannel.open(file, StandardOpenOption.READ, StandardOpenOption.WRITE)) {
				MappedByteBuffer buf = fc.map(FileChannel.MapMode.READ_WRITE, 0, 2L * REGION);
				buf.order(ByteOrder.nativeOrder());
				return new Channel(file, buf);
			}
		}

		void write(int region, long seq, byte[] data) {
			if (data.length > CAPACITY) {
				throw new IllegalArgumentException("Payload " + data.length + " > capacity " + CAPACITY);
			}
			buf.put(region + HEADER, data);
			buf.putInt(region + 8, data.length);
			LONGS.setRelease(buf, region, seq);
		}

		byte[] read(int region) {
			byte[] data = new byte[buf.getInt(region + 8)];
			buf.get(region + HEADER, data);
			return data;
		}

		/** Spins until the region's sequence reaches {@code seq}; false if the channel closed. */
		boolean await(int region, long seq) {
			int spins = 0;
			while ((long) LONGS.getAcquire(buf, region) < seq) {
				if (closed) {
					return false;
				}
				if (++spins < 20_000) {
					Thread.onSpinWait();
				} else if (spins < 40_000) {
					Thread.yield();
				} else {
					LockSupport.parkNanos(50_000); // idle: stop burning a core
				}
			}
			return true;
		}

		void close() throws IOException {
			closed = true;
			Files.deleteIfExists(file);
		}
	}

	public static class Server implements Transport.Server {
		private final List<Thread> workers = new CopyOnWriteArrayList<>();
		private final List<Channel> channels = new CopyOnWriteArrayList<>();

		void attach(Channel channel) {
			channels.add(channel);
			Thread t = new Thread(() -> {
				for (long seq = 1;; seq++) {
					if (!channel.await(REQUEST, seq)) {
						return;
					}
					channel.write(REPLY, seq, channel.read(REQUEST));
				}
			}, "shm-server");
			t.setDaemon(true);
			workers.add(t);
			t.start();
		}

		@Override
		public void close() throws Exception {
			for (Channel c : channels) {
				c.close();
			}
			for (Thread t : workers) {
				t.join(1000);
			}
		}
	}

	public static class Client implements Transport.Client {
		private final Channel channel;
		private long seq;

		Client(Channel channel) {
			this.channel = channel;
		}

		@Override
		public byte[] call(byte[] request) throws IOException {
			long s = ++seq;
			channel.write(REQUEST, s, request);
			if (!channel.await(REPLY, s)) {
				throw new IOException("Channel closed");
			}
			return channel.read(REPLY);
		}

		@Override
		public void close() throws IOException {
			channel.close();
		}
	}
}
