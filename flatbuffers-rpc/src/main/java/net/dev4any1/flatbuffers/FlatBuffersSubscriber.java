package net.dev4any1.flatbuffers;

import java.io.InputStream;
import java.net.Socket;
import java.nio.ByteBuffer;

public class FlatBuffersSubscriber {
	public static void main(String[] args) throws Exception {
		try (Socket socket = new Socket("localhost", 5001); InputStream inputStream = socket.getInputStream()) {

			byte[] data = inputStream.readAllBytes();
			ByteBuffer buffer = ByteBuffer.wrap(data);
			messaging.Message message = messaging.Message.getRootAsMessage(buffer);

			System.out.println("Received: " + message.text());
		}
	}
}