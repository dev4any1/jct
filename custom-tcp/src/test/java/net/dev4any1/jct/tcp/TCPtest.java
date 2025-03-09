package net.dev4any1.jct.tcp;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Date;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class TCPtest {
	private static final String MSG = "TCP echo ";
	private static final int COUNT = 10000;
	private TCPServer server;
	private TCPClient client;

	private Runnable testTCPServer = new Runnable() {
		@Override
		public void run() {
			try {
				server.acceptConnection();
				int count = 0;
				do {
					assertEquals(MSG, server.receive());
					server.send(MSG + "reply");
				} while (++count < COUNT);
			} catch (Exception e) {
				e.printStackTrace();
			}
		}
	};

	@BeforeEach
	public void init() throws Exception {
		server = new TCPServer(6789, 1024);
		client = new TCPClient("localhost", 6789, 1024);
	}

	@Test
	public void testTCPChat() throws Exception {
		new Thread(testTCPServer).start();
		long startTime = System.currentTimeMillis();
		for (int i = 0; i < COUNT; i++) {
			client.send(MSG);
			assertEquals(MSG + "reply", client.receive());
		}
		Thread.sleep(200);
		long took = System.currentTimeMillis() - startTime;
		info(client, "requests processed", took, COUNT);

	}

	@AfterEach
	public void close() throws Exception {
		server.close();
		client.close();
	}

	public static void info(Object o, String message, long duration, int testCount) {
		System.out.println(String.format("[%s] %s (%s) %d %s in %d ms. Rate: %d msg./ms.",
				new Date(System.currentTimeMillis()).toString(), Thread.currentThread().getName(),
				o.getClass().getSimpleName(), testCount, message, duration, (testCount / duration)));
	}
}