package net.dev4any1.jct.arrowflight;

import java.io.Closeable;
import java.nio.charset.StandardCharsets;

import org.apache.arrow.flight.FlightClient;
import org.apache.arrow.flight.FlightStream;
import org.apache.arrow.flight.Location;
import org.apache.arrow.flight.Ticket;
import org.apache.arrow.memory.BufferAllocator;
import org.apache.arrow.memory.RootAllocator;

public class ArrowFlightClient implements Closeable {

	private final FlightClient client;
	private final BufferAllocator allocator;

	public ArrowFlightClient(String host, int port) {
		this.allocator = new RootAllocator();
		Location location = Location.forGrpcInsecure(host, port);
		this.client = FlightClient.builder(allocator, location).build();
	}

    public String sendAndReceive(String message) throws Exception {
        Ticket ticket = new Ticket(message.getBytes(StandardCharsets.UTF_8));
        try (FlightStream stream = client.getStream(ticket)) {
            stream.next();
            byte[] response = new byte[stream.getRoot().getRowCount()];
            stream.getLatestMetadata().getBytes(0, response);
            return new String(response, StandardCharsets.UTF_8);
        }
    }

	public void close() {
		try {
			client.close();
		} catch (InterruptedException e) {
			e.printStackTrace();
		}
		allocator.close();
	}
}