package net.dev4any1.jct.tcp;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;

import net.dev4any1.jct.core.Frames;
import net.dev4any1.jct.core.SocketServer;
import net.dev4any1.jct.core.Transport;

/** Baseline: raw blocking sockets, 4-byte length prefix, no serialization library. */
public class TcpTransport implements Transport<TcpTransport.Server> {

	@Override
	public String id() {
		return "custom-tcp";
	}

	@Override
	public String name() {
		return "Custom TCP";
	}

	@Override
	public String description() {
		return "java.net.Socket, TCP_NODELAY, 4-byte length-prefixed frames, thread per connection (baseline)";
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
			DataInputStream in = new DataInputStream(new BufferedInputStream(socket.getInputStream(), 65536));
			DataOutputStream out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream(), 65536));
			byte[] frame;
			while ((frame = Frames.read(in)) != null) {
				Frames.write(out, frame);
			}
		}
	}

	public static class Client implements Transport.Client {
		private final Socket socket;
		private final DataInputStream in;
		private final DataOutputStream out;

		Client(Socket socket) throws IOException {
			this.socket = socket;
			this.in = new DataInputStream(new BufferedInputStream(socket.getInputStream(), 65536));
			this.out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream(), 65536));
		}

		@Override
		public byte[] call(byte[] request) throws IOException {
			Frames.write(out, request);
			byte[] reply = Frames.read(in);
			if (reply == null) {
				throw new IOException("Server closed the connection");
			}
			return reply;
		}

		@Override
		public void close() throws IOException {
			socket.close();
		}
	}
}
