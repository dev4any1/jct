package net.dev4any1.jct.websockets;

import java.net.InetSocketAddress;
import java.net.URI;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

public class WSLoadTest {
	@Test
	void testSendMessageThroughput() throws Exception {
		WSServer server = new WSServer(new InetSocketAddress("localhost", 8080));
		server.startServer();

		WSClient client = new WSClient(new URI("ws://localhost:8080"));
		client.connectBlocking();

		int messageCount = 10_000;
		long startTime = System.currentTimeMillis();

		for (int i = 0; i < messageCount; i++) {
			client.send("Message " + i);
		}

		long endTime = System.currentTimeMillis();
		long totalTime = endTime - startTime;

		System.out.println("Total time for " + messageCount + " messages: " + totalTime + " ms");
		System.out.println("Throughput: " + (messageCount / (totalTime / 1000.0)) + " messages/second");

		client.disconnect();
		server.stopServer();
	}

	@Test
	void testSendAndReceiveThroughput() throws Exception {
		// Start the WebSocket server
		WSServer server = new WSServer(new InetSocketAddress("localhost", 8080));
		server.startServer();

		// Create and connect the WebSocket client
		WSClient client = new WSClient(new URI("ws://localhost:8080"));
		client.connectBlocking();

		int messageCount = 10_000;
		long startTime = System.currentTimeMillis();

		// Send and receive messages sequentially
		for (int i = 0; i < messageCount; i++) {
			String response = client.sendAndReceive("Message " + i, 1, TimeUnit.SECONDS);
			if (!response.equals("Echo: Message " + i)) {
				throw new AssertionError("Unexpected response: " + response);
			}
		}

		long endTime = System.currentTimeMillis();
		long totalTime = endTime - startTime;

		// Calculate throughput and average latency
		double throughput = (double) messageCount / (totalTime / 1000.0);
		double averageLatency = (double) totalTime / messageCount;

		System.out.println("Total time for " + messageCount + " messages: " + totalTime + " ms");
		System.out.println("Throughput: " + throughput + " messages/second");
		System.out.println("Average latency: " + averageLatency + " ms/message");

		// Disconnect client and stop server
		client.disconnect();
		server.stopServer();
	}
}
