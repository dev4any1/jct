package net.dev4any1.jct.grpc;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.concurrent.TimeUnit;

import com.google.protobuf.ByteString;

import io.grpc.ManagedChannel;
import io.grpc.netty.shaded.io.grpc.netty.NettyChannelBuilder;
import io.grpc.netty.shaded.io.grpc.netty.NettyServerBuilder;
import io.grpc.stub.StreamObserver;
import net.dev4any1.jct.core.Transport;
import net.dev4any1.jct.grpc.proto.EchoMessage;
import net.dev4any1.jct.grpc.proto.EchoServiceGrpc;

/** gRPC unary {@code Echo(EchoMessage) returns (EchoMessage)} over real HTTP/2 on loopback. */
public class GrpcTransport implements Transport<GrpcTransport.Server> {

	@Override
	public String id() {
		return "grpc";
	}

	@Override
	public String name() {
		return "gRPC";
	}

	@Override
	public String description() {
		return "grpc-java 1.68 unary call, protobuf {id, bytes}, HTTP/2 via grpc-netty-shaded, blocking stub";
	}

	@Override
	public Server startServer() throws IOException {
		return new Server();
	}

	@Override
	public Client connect(Server server) {
		return new Client(server.server.getPort());
	}

	static final class EchoService extends EchoServiceGrpc.EchoServiceImplBase {
		@Override
		public void echo(EchoMessage request, StreamObserver<EchoMessage> response) {
			response.onNext(EchoMessage.newBuilder().setId(request.getId()).setPayload(request.getPayload()).build());
			response.onCompleted();
		}
	}

	public static class Server implements Transport.Server {
		final io.grpc.Server server;

		Server() throws IOException {
			server = NettyServerBuilder.forAddress(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0))
					.directExecutor() // echo never blocks: answer on the event loop
					.maxInboundMessageSize(64 * 1024 * 1024).addService(new EchoService()).build().start();
		}

		@Override
		public void close() throws InterruptedException {
			server.shutdownNow().awaitTermination(5, TimeUnit.SECONDS);
		}
	}

	public static class Client implements Transport.Client {
		private final ManagedChannel channel;
		private final EchoServiceGrpc.EchoServiceBlockingStub stub;
		private long nextId;

		Client(int port) {
			channel = NettyChannelBuilder.forAddress("127.0.0.1", port).usePlaintext()
					.maxInboundMessageSize(64 * 1024 * 1024).build();
			stub = EchoServiceGrpc.newBlockingStub(channel);
		}

		@Override
		public byte[] call(byte[] request) throws IOException {
			long id = nextId++;
			EchoMessage reply = stub.withDeadlineAfter(5, TimeUnit.SECONDS)
					.echo(EchoMessage.newBuilder().setId(id).setPayload(ByteString.copyFrom(request)).build());
			if (reply.getId() != id) {
				throw new IOException("Reply id " + reply.getId() + " != request id " + id);
			}
			return reply.getPayload().toByteArray();
		}

		@Override
		public void close() throws InterruptedException {
			channel.shutdownNow().awaitTermination(5, TimeUnit.SECONDS);
		}
	}
}
