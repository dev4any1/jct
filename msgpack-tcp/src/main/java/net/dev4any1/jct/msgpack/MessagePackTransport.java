package net.dev4any1.jct.msgpack;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.net.Socket;

import org.msgpack.core.MessagePack;
import org.msgpack.core.MessagePacker;
import org.msgpack.core.MessageUnpacker;

import net.dev4any1.jct.core.SocketServer;
import net.dev4any1.jct.core.Transport;

/**
 * Each message is a MessagePack array {@code [id: int, payload: bin]} written straight onto a TCP
 * stream; MessagePack is self-delimiting, so no extra framing is needed. The server fully decodes
 * every request and encodes a new reply.
 */
public class MessagePackTransport implements Transport<MessagePackTransport.Server> {

	@Override
	public String id() {
		return "msgpack-tcp";
	}

	@Override
	public String name() {
		return "MessagePack / TCP";
	}

	@Override
	public String description() {
		return "msgpack-core, [id, bin] array per message, self-delimiting stream over java.net.Socket";
	}

	@Override
	public Server startServer() throws IOException {
		return (Server) new Server().start();
	}

	@Override
	public Client connect(Server server) throws IOException {
		return new Client(server.newClientSocket());
	}

	public static class Server extends SocketServer {
		Server() throws IOException {
		}

		@Override
		protected void handle(Socket socket) throws IOException {
			try (MessageUnpacker in = MessagePack
					.newDefaultUnpacker(new BufferedInputStream(socket.getInputStream(), 65536));
					MessagePacker out = MessagePack
							.newDefaultPacker(new BufferedOutputStream(socket.getOutputStream(), 65536))) {
				while (in.hasNext()) { // blocks until data or EOF
					in.unpackArrayHeader();
					long id = in.unpackLong();
					byte[] payload = in.readPayload(in.unpackBinaryHeader());
					out.packArrayHeader(2).packLong(id).packBinaryHeader(payload.length).writePayload(payload);
					out.flush();
				}
			}
		}
	}

	public static class Client implements Transport.Client {
		private final Socket socket;
		private final MessageUnpacker in;
		private final MessagePacker out;
		private long nextId;

		Client(Socket socket) throws IOException {
			this.socket = socket;
			this.in = MessagePack.newDefaultUnpacker(new BufferedInputStream(socket.getInputStream(), 65536));
			this.out = MessagePack.newDefaultPacker(new BufferedOutputStream(socket.getOutputStream(), 65536));
		}

		@Override
		public byte[] call(byte[] request) throws IOException {
			long id = nextId++;
			out.packArrayHeader(2).packLong(id).packBinaryHeader(request.length).writePayload(request);
			out.flush();
			in.unpackArrayHeader();
			long replyId = in.unpackLong();
			byte[] reply = in.readPayload(in.unpackBinaryHeader());
			if (replyId != id) {
				throw new IOException("Reply id " + replyId + " != request id " + id);
			}
			return reply;
		}

		@Override
		public void close() throws IOException {
			socket.close();
		}
	}
}
