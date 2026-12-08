package net.dev4any1.jct.zeromq;

import java.io.IOException;

import org.zeromq.SocketType;
import org.zeromq.ZMQ;
import org.zeromq.ZMQException;

import net.dev4any1.jct.core.Transport;

/**
 * ZeroMQ REQ/REP. ZeroMQ sockets are not thread-safe, so the REP socket is used only by its
 * server thread; shutdown terminates the context, which unblocks {@code recv} with ETERM.
 */
public class ZeroMQTransport implements Transport<ZeroMQTransport.Server> {

	@Override
	public String id() {
		return "zeromq";
	}

	@Override
	public String name() {
		return "ZeroMQ (JeroMQ)";
	}

	@Override
	public String description() {
		return "JeroMQ 0.6 REQ/REP over tcp://127.0.0.1, single-threaded REP server fair-queuing all clients";
	}

	@Override
	public Server startServer() {
		return new Server();
	}

	@Override
	public Client connect(Server server) {
		return new Client(server.port);
	}

	public static class Server implements Transport.Server {
		private final ZMQ.Context context = ZMQ.context(1);
		private final Thread thread;
		final int port;

		Server() {
			ZMQ.Socket socket = context.socket(SocketType.REP);
			port = socket.bindToRandomPort("tcp://127.0.0.1");
			// the socket is handed to the server thread (Thread.start is a full barrier) and never touched here again
			thread = new Thread(() -> serve(socket), "zmq-rep");
			thread.setDaemon(true);
			thread.start();
		}

		private static void serve(ZMQ.Socket socket) {
			try {
				while (true) {
					byte[] msg = socket.recv(0);
					if (msg == null) {
						break;
					}
					socket.send(msg, 0);
				}
			} catch (ZMQException e) {
				if (e.getErrorCode() != ZMQ.Error.ETERM.getCode()) {
					e.printStackTrace();
				}
			} finally {
				socket.setLinger(0);
				socket.close();
			}
		}

		@Override
		public void close() throws InterruptedException {
			context.term(); // blocks until the server thread has closed its socket
			thread.join(1000);
		}
	}

	public static class Client implements Transport.Client {
		private final ZMQ.Context context = ZMQ.context(1);
		private final ZMQ.Socket socket;

		Client(int port) {
			socket = context.socket(SocketType.REQ);
			socket.setReceiveTimeOut(5000);
			socket.connect("tcp://127.0.0.1:" + port);
		}

		@Override
		public byte[] call(byte[] request) throws IOException {
			socket.send(request, 0);
			byte[] reply = socket.recv(0);
			if (reply == null) {
				throw new IOException("Timeout waiting for ZeroMQ reply");
			}
			return reply;
		}

		@Override
		public void close() {
			socket.setLinger(0);
			socket.close();
			context.term();
		}
	}
}
