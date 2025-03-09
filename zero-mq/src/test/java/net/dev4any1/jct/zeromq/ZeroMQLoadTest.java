package net.dev4any1.jct.zeromq;

import org.junit.jupiter.api.Test;
import java.util.concurrent.TimeUnit;

class ZeroMQLoadTest {

	@Test
	void testSendAndReceiveThroughput() {
		ZeroMQServer server = new ZeroMQServer();
		server.start();

		ZeroMQClient client = new ZeroMQClient();
		client.connect();

		int messageCount = 10_000;
		long startTime = System.currentTimeMillis();

		for (int i = 0; i < messageCount; i++) {
			String response = client.sendAndReceive("Message " + i, 1, TimeUnit.SECONDS);
			if (!response.equals("Message " + i)) {
				throw new AssertionError("Unexpected response: " + response);
			}
		}

		long endTime = System.currentTimeMillis();
		long totalTime = endTime - startTime;

		double throughput = (double) messageCount / (totalTime / 1000.0);
		double averageLatency = (double) totalTime / messageCount;

		System.out.println("Total time for " + messageCount + " messages: " + totalTime + " ms");
		System.out.println("Throughput: " + throughput + " messages/second");
		System.out.println("Average latency: " + averageLatency + " ms/message");

		client.disconnect();
		server.stop();
	}
}