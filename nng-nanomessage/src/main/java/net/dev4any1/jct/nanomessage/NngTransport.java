package net.dev4any1.jct.nanomessage;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.util.concurrent.ThreadLocalRandom;

import net.dev4any1.jct.core.SocketServer;
import net.dev4any1.jct.core.Transport;

/**
 * NNG/nanomsg REQ/REP. The native libraries (and the jnanomsg JNA binding) are not available as
 * Maven artifacts, so this speaks the SP wire protocol directly; see {@link SpProtocol}.
 */
public class NngTransport implements Transport<NngTransport.Server> {

	@Override
	public String id() {
		return "nng";
	}

	@Override
	public String name() {
		return "NNG / nanomsg SP";
	}

	@Override
	public String description() {
		return "SP REQ/REP wire protocol over TCP (u64 size + request-id header), pure Java, no native lib";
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
			SpProtocol.handshake(in, out, SpProtocol.REP, SpProtocol.REQ);
			SpProtocol.Message m;
			while ((m = SpProtocol.receive(in)) != null) {
				SpProtocol.send(out, m.header(), m.payload());
			}
		}
	}

	public static class Client implements Transport.Client {
		private final Socket socket;
		private final DataInputStream in;
		private final DataOutputStream out;
		private int nextId = ThreadLocalRandom.current().nextInt();

		Client(Socket socket) throws IOException {
			this.socket = socket;
			in = new DataInputStream(new BufferedInputStream(socket.getInputStream(), 65536));
			out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream(), 65536));
			SpProtocol.handshake(in, out, SpProtocol.REQ, SpProtocol.REP);
		}

		@Override
		public byte[] call(byte[] request) throws IOException {
			int id = (nextId++) | 0x80000000;
			SpProtocol.send(out, id, request);
			while (true) {
				SpProtocol.Message m = SpProtocol.receive(in);
				if (m == null) {
					throw new IOException("Server closed the connection");
				}
				if (m.header() == id) {
					return m.payload();
				}
				// REQ semantics: silently drop replies to earlier (abandoned) requests
			}
		}

		@Override
		public void close() throws IOException {
			socket.close();
		}
	}
}
