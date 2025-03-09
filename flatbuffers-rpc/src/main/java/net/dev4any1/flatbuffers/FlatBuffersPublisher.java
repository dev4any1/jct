package net.dev4any1.flatbuffers;

import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;

import com.google.flatbuffers.FlatBufferBuilder;

public class FlatBuffersPublisher {
	public static void main(String[] args) throws Exception {
		ServerSocket serverSocket = new ServerSocket(5001);
		System.out.println("FlatBuffers Publisher running on port 5001...");

		while (true) {
			try (Socket socket = serverSocket.accept(); OutputStream outputStream = socket.getOutputStream()) {

				FlatBufferBuilder builder = new FlatBufferBuilder(1024);
				int messageOffset = builder.createString("Hello from FlatBuffers Publisher!");
				messaging.Message.startMessage(builder);
				messaging.Message.addText(builder, messageOffset);
				int endMessage = messaging.Message.endMessage(builder);
				builder.finish(endMessage);

				ByteBuffer buffer = builder.dataBuffer();
				outputStream.write(buffer.array(), buffer.position(), buffer.remaining());
			}
		}
	}
}