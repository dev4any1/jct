package net.dev4any1.jct.arrowflight;

import java.io.Closeable;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.concurrent.Executors;

import org.apache.arrow.flight.FlightServer;
import org.apache.arrow.flight.Location;
import org.apache.arrow.flight.NoOpFlightProducer;
import org.apache.arrow.flight.Ticket;
import org.apache.arrow.memory.ArrowBuf;
import org.apache.arrow.memory.BufferAllocator;
import org.apache.arrow.memory.RootAllocator;
import org.apache.arrow.vector.VectorSchemaRoot;
import org.apache.arrow.vector.types.pojo.Schema;

public class ArrowFlightServer implements Closeable {
	private final FlightServer server;
	private final BufferAllocator allocator;

	public ArrowFlightServer(String host, int port) {
		this.allocator = new RootAllocator();
		Location location = Location.forGrpcInsecure(host, port);
		this.server = FlightServer.builder(allocator, location, new SimpleFlightProducer(allocator))
				.executor(Executors.newCachedThreadPool()).build();
	}

	public void start() throws Exception {
		server.start();
		System.out.println("Arrow Flight Server started on port " + server.getPort());
	}

	@Override
	public void close() {
		try {
			server.close();
		} catch (InterruptedException e) {
			e.printStackTrace();
		}
		allocator.close();
		System.out.println("Arrow Flight Server closed.");
	}

	static class SimpleFlightProducer extends NoOpFlightProducer {
		private final BufferAllocator allocator;

		public SimpleFlightProducer(BufferAllocator allocator) {
			this.allocator = allocator;
		}

		@Override
		public void getStream(CallContext context, Ticket ticket, ServerStreamListener listener) {
			String replyMessage = new String(ticket.getBytes(), StandardCharsets.UTF_8) + " reply";
			try (VectorSchemaRoot root = VectorSchemaRoot.create(new Schema(Collections.emptyList()), allocator);
					ArrowBuf metadataBuffer = allocator.buffer(replyMessage.length())) {
				// Write the reply message into the buffer
				metadataBuffer.writeBytes(replyMessage.getBytes(StandardCharsets.UTF_8));
				listener.start(root);
				listener.putMetadata(metadataBuffer);
				listener.completed();
			}
		}
	}
}