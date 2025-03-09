package net.dev4any1.jct.redis;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import redis.clients.jedis.JedisPubSub;
import redis.embedded.RedisServer;

public class RedisTest {

	private static final int NUM_MESSAGES = 10_000;
	private static RedisServer redisServer;
	RedisPublisher publisher;
	RedisSubscriber subscriber;

	@BeforeAll
	public static void setUp() throws Exception {
		redisServer = RedisServer.builder().port(6379).setting("maxmemory 128M").build();
		redisServer.start();
	}

	@AfterAll
	public static void tearDown() {
		if (redisServer != null) {
			redisServer.stop();
		}
	}

	@BeforeEach
	public void init() {
		publisher = new RedisPublisher().connect("localhost", 6379);
		subscriber = new RedisSubscriber().connect("localhost", 6379);
		subscriber.subscribe("request_channel", new JedisPubSub() {
			@Override
			public void onMessage(String channel, String message) {
			}
		});
	}

	@AfterEach
	public void close() {
		subscriber.close();
		publisher.close();
	}

	@Test
	public void testRedisLatency() throws Exception {
		long startTime = System.currentTimeMillis();
		for (int i = 0; i < NUM_MESSAGES; i++) {
			publisher.publish("request_channel", "Message " + i);
		}
		long endTime = System.currentTimeMillis();
		Thread.sleep(200);
		System.out.println("Average throughput: " + (double) NUM_MESSAGES / (endTime - startTime) + " msgs/ms");
		System.out.println("Average message latency: " + (double) (endTime - startTime) / NUM_MESSAGES + " ms");
	}
}
