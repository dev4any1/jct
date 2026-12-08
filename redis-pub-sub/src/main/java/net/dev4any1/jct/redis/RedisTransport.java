package net.dev4any1.jct.redis;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import net.dev4any1.jct.core.Transport;
import redis.clients.jedis.BinaryJedisPubSub;
import redis.clients.jedis.Jedis;
import redis.embedded.RedisServer;

/**
 * Request/reply through a Redis broker. The client PUBLISHes {@code [len:u16][replyChannel][payload]}
 * to {@code jct:req}; an echo service SUBSCRIBEd to {@code jct:req} PUBLISHes the payload to the
 * client's private reply channel. One round trip = 2 publishes + 2 deliveries via the broker.
 */
public class RedisTransport implements Transport<RedisTransport.Server> {
	static final byte[] REQUEST_CHANNEL = "jct:req".getBytes(StandardCharsets.UTF_8);

	@Override
	public String id() {
		return "redis-pub-sub";
	}

	@Override
	public String name() {
		return "Redis pub/sub";
	}

	@Override
	public String description() {
		return "Jedis 5 PUBLISH/SUBSCRIBE through embedded redis-server; request + reply = 2 broker hops";
	}

	@Override
	public Server startServer() throws Exception {
		return new Server();
	}

	@Override
	public Client connect(Server server) throws Exception {
		return new Client(server.port);
	}

	static int freePort() throws IOException {
		try (ServerSocket s = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
			return s.getLocalPort();
		}
	}

	/** Subscribes on a background thread and waits until the subscription is active. */
	static Thread subscribe(Jedis jedis, BinaryJedisPubSub pubSub, CountDownLatch subscribed, byte[] channel)
			throws InterruptedException {
		Thread t = new Thread(() -> {
			try {
				jedis.subscribe(pubSub, channel);
			} catch (Exception e) {
				// connection closed on shutdown
			}
		}, "redis-sub");
		t.setDaemon(true);
		t.start();
		if (!subscribed.await(5, TimeUnit.SECONDS)) {
			throw new IllegalStateException("Redis SUBSCRIBE did not complete");
		}
		return t;
	}

	public static class Server implements Transport.Server {
		final int port;
		private final RedisServer redis;
		private final Jedis subscriber;
		private final Jedis publisher;
		private final BinaryJedisPubSub echo;

		Server() throws Exception {
			port = freePort();
			redis = RedisServer.builder().port(port).setting("bind 127.0.0.1").setting("maxmemory 128M")
					.setting("save \"\"").build();
			redis.start();
			subscriber = new Jedis("127.0.0.1", port);
			publisher = new Jedis("127.0.0.1", port);
			CountDownLatch subscribed = new CountDownLatch(1);
			echo = new BinaryJedisPubSub() {
				@Override
				public void onSubscribe(byte[] channel, int count) {
					subscribed.countDown();
				}

				@Override
				public void onMessage(byte[] channel, byte[] message) {
					ByteBuffer m = ByteBuffer.wrap(message);
					byte[] replyTo = new byte[m.getShort() & 0xFFFF];
					m.get(replyTo);
					byte[] payload = new byte[m.remaining()];
					m.get(payload);
					publisher.publish(replyTo, payload);
				}
			};
			subscribe(subscriber, echo, subscribed, REQUEST_CHANNEL);
		}

		@Override
		public void close() {
			try {
				echo.unsubscribe();
			} catch (Exception ignored) {
			}
			subscriber.close();
			publisher.close();
			redis.stop();
		}
	}

	public static class Client implements Transport.Client {
		private final Jedis publisher;
		private final Jedis subscriber;
		private final BinaryJedisPubSub inbox;
		private final BlockingQueue<byte[]> replies = new LinkedBlockingQueue<>();
		private final byte[] replyChannel;

		Client(int port) throws InterruptedException {
			replyChannel = ("jct:rep:" + UUID.randomUUID()).getBytes(StandardCharsets.UTF_8);
			publisher = new Jedis("127.0.0.1", port);
			subscriber = new Jedis("127.0.0.1", port);
			CountDownLatch subscribed = new CountDownLatch(1);
			inbox = new BinaryJedisPubSub() {
				@Override
				public void onSubscribe(byte[] channel, int count) {
					subscribed.countDown();
				}

				@Override
				public void onMessage(byte[] channel, byte[] message) {
					replies.add(message);
				}
			};
			subscribe(subscriber, inbox, subscribed, replyChannel);
		}

		@Override
		public byte[] call(byte[] request) throws Exception {
			ByteBuffer m = ByteBuffer.allocate(2 + replyChannel.length + request.length);
			m.putShort((short) replyChannel.length).put(replyChannel).put(request);
			publisher.publish(REQUEST_CHANNEL, m.array());
			byte[] reply = replies.poll(5, TimeUnit.SECONDS);
			if (reply == null) {
				throw new IOException("Timeout waiting for Redis reply");
			}
			return reply;
		}

		@Override
		public void close() {
			try {
				inbox.unsubscribe();
			} catch (Exception ignored) {
			}
			subscriber.close();
			publisher.close();
		}
	}
}
