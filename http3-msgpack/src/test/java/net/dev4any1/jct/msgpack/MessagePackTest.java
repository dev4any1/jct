package net.dev4any1.jct.msgpack;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.OutputStream;
import java.net.Socket;

import org.junit.jupiter.api.Test;
import org.msgpack.core.MessageBufferPacker;
import org.msgpack.core.MessagePack;

public class MessagePackTest {
	private static final int PORT = 5000;
	private static final int NUM_MESSAGES = 10_000;

	@Test
	public void testMessagePackLatency() throws Exception {

		MessagePackPublisher publisher = new MessagePackPublisher() {
			@Override
			public void handleClient(Socket socket) {
				try (OutputStream outputStream = socket.getOutputStream();
						MessageBufferPacker packer = MessagePack.newDefaultBufferPacker()) {
					for (int i = 0; i < NUM_MESSAGES; i++) {
						packer.clear();
						packer.packString("Message " + i);
						outputStream.write(packer.toByteArray());
						outputStream.flush(); // Ensure message is sent immediately
					}
				} catch (Exception e) {
					e.printStackTrace();
				}
			}
		};

		MessagePackSubscriber subscriber = new MessagePackSubscriber();

		publisher.init(PORT);
		Thread.sleep(500); // Wait for the server to start
		subscriber.init("localhost", PORT);

		long startTime = System.currentTimeMillis();

		for (int i = 0; i < NUM_MESSAGES; i++) {
			String received = subscriber.subscribe();
			assertEquals("Message " + i, received);
		}

		long endTime = System.currentTimeMillis();
		double latencyPerMessage = (double) NUM_MESSAGES / (endTime - startTime);
		System.out.println("10K Took: " + (endTime - startTime) + " ms. Average msg/msec: " + latencyPerMessage);

		subscriber.close();
		publisher.close();
	}
}