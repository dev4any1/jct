package net.dev4any1.jct.core;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Blocking TCP server on loopback with one thread per connection. Subclasses implement
 * {@link #handle(Socket)}, which should loop until the peer closes the connection.
 */
public abstract class SocketServer implements Transport.Server {
	private final ServerSocket serverSocket;
	private final Set<Socket> connections = ConcurrentHashMap.newKeySet();
	private volatile boolean running = true;

	protected SocketServer() throws IOException {
		serverSocket = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
	}

	/** Starts accepting; call once the subclass is fully constructed. */
	public SocketServer start() {
		Thread acceptor = new Thread(this::acceptLoop, getClass().getSimpleName() + "-acceptor");
		acceptor.setDaemon(true);
		acceptor.start();
		return this;
	}

	public int port() {
		return serverSocket.getLocalPort();
	}

	protected abstract void handle(Socket socket) throws Exception;

	private void acceptLoop() {
		while (running) {
			try {
				Socket socket = serverSocket.accept();
				socket.setTcpNoDelay(true);
				connections.add(socket);
				Thread t = new Thread(() -> serve(socket), getClass().getSimpleName() + "-conn");
				t.setDaemon(true);
				t.start();
			} catch (IOException e) {
				if (running) {
					e.printStackTrace();
				}
			}
		}
	}

	private void serve(Socket socket) {
		try (socket) {
			handle(socket);
		} catch (SocketException e) {
			// connection closed during shutdown
		} catch (Exception e) {
			if (running) {
				e.printStackTrace();
			}
		} finally {
			connections.remove(socket);
		}
	}

	@Override
	public void close() throws IOException {
		running = false;
		serverSocket.close();
		for (Socket s : connections) {
			s.close();
		}
	}

	/** Connects a client socket to this server with Nagle disabled. */
	public Socket newClientSocket() throws IOException {
		Socket socket = new Socket(InetAddress.getLoopbackAddress(), port());
		socket.setTcpNoDelay(true);
		return socket;
	}
}
