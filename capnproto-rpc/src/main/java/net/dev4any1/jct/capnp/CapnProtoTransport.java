package net.dev4any1.jct.capnp;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.channels.SocketChannel;
import java.util.Optional;

import org.capnproto.MessageBuilder;
import org.capnproto.MessageReader;
import org.capnproto.ReaderOptions;
import org.capnproto.Serialize;

import net.dev4any1.jct.core.SocketServer;
import net.dev4any1.jct.core.Transport;

/**
 * Cap'n Proto {@code Message {id, payload}} using the standard stream framing (segment table +
 * segments) over a blocking SocketChannel. capnproto-java has no released RPC layer, so this is
 * Cap'n Proto serialization with a simple request/reply exchange on top.
 */
public class CapnProtoTransport implements Transport<CapnProtoTransport.Server> {
	static final ReaderOptions OPTIONS = new ReaderOptions(64L * 1024 * 1024, 64);

	@Override
	public String id() {
		return "capnproto";
	}

	@Override
	public String name() {
		return "Cap'n Proto / TCP";
	}

	@Override
	public String description() {
		return "capnproto-java 0.1.16, Message{id, payload} struct, standard segment framing on a SocketChannel";
	}

	@Override
	public Server startServer() throws IOException {
		return (Server) new Server().start();
	}

	@Override
	public Client connect(Server server) throws IOException {
		SocketChannel ch = SocketChannel.open(new InetSocketAddress(InetAddress.getLoopbackAddress(), server.port()));
		ch.socket().setTcpNoDelay(true);
		return new Client(ch);
	}

	static void write(SocketChannel ch, long id, org.capnproto.Data.Reader payload) throws IOException {
		MessageBuilder mb = new MessageBuilder();
		EchoProto.Message.Builder m = mb.initRoot(EchoProto.Message.factory);
		m.setId(id);
		m.setPayload(payload);
		Serialize.write(ch, mb);
	}

	public static class Server extends SocketServer {
		Server() throws IOException {
		}

		@Override
		protected void handle(Socket socket) throws IOException {
			// SocketServer accepts plain sockets; wrap the stream in channels for Serialize
			var in = java.nio.channels.Channels.newChannel(socket.getInputStream());
			var out = java.nio.channels.Channels.newChannel(socket.getOutputStream());
			while (true) {
				Optional<MessageReader> msg = Serialize.tryRead(in, OPTIONS);
				if (msg.isEmpty()) {
					return;
				}
				EchoProto.Message.Reader req = msg.get().getRoot(EchoProto.Message.factory);
				MessageBuilder mb = new MessageBuilder();
				EchoProto.Message.Builder reply = mb.initRoot(EchoProto.Message.factory);
				reply.setId(req.getId());
				reply.setPayload(req.getPayload());
				Serialize.write(out, mb);
			}
		}
	}

	public static class Client implements Transport.Client {
		private final SocketChannel channel;
		private long nextId;

		Client(SocketChannel channel) {
			this.channel = channel;
		}

		@Override
		public byte[] call(byte[] request) throws IOException {
			long id = nextId++;
			write(channel, id, new org.capnproto.Data.Reader(request));
			EchoProto.Message.Reader reply = Serialize.read(channel, OPTIONS).getRoot(EchoProto.Message.factory);
			if (reply.getId() != id) {
				throw new IOException("Reply id " + reply.getId() + " != request id " + id);
			}
			return reply.getPayload().toArray();
		}

		@Override
		public void close() throws IOException {
			channel.close();
		}
	}
}
