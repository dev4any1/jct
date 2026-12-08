package net.dev4any1.jct.arrowflight;

import java.io.IOException;
import java.util.Iterator;

import org.apache.arrow.flight.Action;
import org.apache.arrow.flight.FlightClient;
import org.apache.arrow.flight.FlightServer;
import org.apache.arrow.flight.Location;
import org.apache.arrow.flight.NoOpFlightProducer;
import org.apache.arrow.flight.Result;
import org.apache.arrow.memory.BufferAllocator;
import org.apache.arrow.memory.RootAllocator;

import net.dev4any1.jct.core.Transport;

/**
 * Arrow Flight {@code DoAction("echo", body)} returning a single {@code Result}. Flight is built
 * for bulk columnar streams (DoGet/DoPut); this measures its per-call RPC overhead, which is what
 * matters for request/reply messaging.
 */
public class ArrowFlightTransport implements Transport<ArrowFlightTransport.Server> {

	@Override
	public String id() {
		return "arrow-flight";
	}

	@Override
	public String name() {
		return "Arrow Flight";
	}

	@Override
	public String description() {
		return "Arrow Flight 18.3 DoAction(\"echo\") -> one Result, gRPC/HTTP2 underneath (per-call RPC overhead)";
	}

	@Override
	public Server startServer() throws IOException {
		return new Server();
	}

	@Override
	public Client connect(Server server) {
		return new Client(server.server.getPort());
	}

	static final class EchoProducer extends NoOpFlightProducer {
		@Override
		public void doAction(CallContext context, Action action, StreamListener<Result> listener) {
			listener.onNext(new Result(action.getBody()));
			listener.onCompleted();
		}
	}

	public static class Server implements Transport.Server {
		private final BufferAllocator allocator = new RootAllocator();
		final FlightServer server;

		Server() throws IOException {
			server = FlightServer.builder(allocator, Location.forGrpcInsecure("127.0.0.1", 0), new EchoProducer())
					.build().start();
		}

		@Override
		public void close() throws Exception {
			server.shutdown();
			server.awaitTermination();
			server.close();
			allocator.close();
		}
	}

	public static class Client implements Transport.Client {
		private final BufferAllocator allocator = new RootAllocator();
		private final FlightClient client;

		Client(int port) {
			client = FlightClient.builder(allocator, Location.forGrpcInsecure("127.0.0.1", port)).build();
		}

		@Override
		public byte[] call(byte[] request) throws IOException {
			Iterator<Result> results = client.doAction(new Action("echo", request));
			if (!results.hasNext()) {
				throw new IOException("No result from DoAction");
			}
			byte[] body = results.next().getBody();
			while (results.hasNext()) { // drain to complete the call
				results.next();
			}
			return body;
		}

		@Override
		public void close() throws Exception {
			client.close();
			allocator.close();
		}
	}
}
