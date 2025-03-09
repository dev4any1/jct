package net.dev4any1.jct.arrowflight;

import java.util.Date;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class ArrowFlightTest {
	private static final String MSG = "ArrowFlight echo ";
	private static final int COUNT = 10000;
	private ArrowFlightServer server;
	private ArrowFlightClient client;

	@BeforeEach
	public void init() throws Exception {
		server = new ArrowFlightServer("localhost", 8080);
		client = new ArrowFlightClient("localhost", 8080);
		server.start();
	}

	@Test
	public void testGRPCChat() throws Exception {
		long startTime = System.currentTimeMillis();
		for (int i = 0; i < COUNT; i++) {
			client.sendAndReceive(MSG + i);
		}
		long took = System.currentTimeMillis() - startTime;
		info(client, "requests processed", took, COUNT);
	}

	@AfterEach
	public void close() {
		server.close();
		client.close();
	}

	public static void info(Object o, String message, long duration, int testCount) {
		System.out.println(String.format("[%s] %s (%s) %d %s in %d ms. Rate: %d msg./ms.",
				new Date(System.currentTimeMillis()).toString(), Thread.currentThread().getName(),
				o.getClass().getSimpleName(), testCount, message, duration, (testCount / duration)));
	}
}