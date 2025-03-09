package net.dev4any1.flatbuffers;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;

import org.junit.jupiter.api.Test;

public class FlatBuffersTest {
	@Test
	public void testFlatBuffersExchange() throws Exception {
		Thread publisherThread = new Thread(() -> {
			try {
				FlatBuffersPublisher.main(new String[] {});
			} catch (Exception ignored) {
			}
		});
		publisherThread.start();
		Thread.sleep(3000);

		ByteArrayOutputStream outContent = new ByteArrayOutputStream();
		System.setOut(new PrintStream(outContent));

		FlatBuffersSubscriber.main(new String[] {});

		assertTrue(outContent.toString().contains("Hello from FlatBuffers Publisher!"));
	}
}
