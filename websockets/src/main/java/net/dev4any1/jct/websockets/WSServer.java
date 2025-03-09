package net.dev4any1.jct.websockets;

import java.net.InetSocketAddress;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.java_websocket.WebSocket;
import org.java_websocket.handshake.ClientHandshake;
import org.java_websocket.server.WebSocketServer;

public class WSServer extends WebSocketServer {

	private final ExecutorService executor = Executors.newFixedThreadPool(10);

	public WSServer(InetSocketAddress address) {
		super(address);
	}

	@Override
	public void onClose(WebSocket connection, int code, String reason, boolean remote) {
		System.out.println(
				"Socket closed: " + connection.getRemoteSocketAddress() + " | Code: " + code + " | Reason: " + reason);
	}

	@Override
	public void onError(WebSocket connection, Exception ex) {
		System.err.println("Error: " + ex.getMessage());
	}

	@Override
	public void onMessage(WebSocket connection, String message) {
		executor.submit(() -> {
			//System.out.println("Received message: " + message);
			connection.send("Echo: " + message);
		});
	}

	@Override
	public void onOpen(WebSocket connection, ClientHandshake handshake) {
		System.out.println("Socket opened: " + connection.getRemoteSocketAddress());
	}

	@Override
	public void onStart() {
		System.out.println("Server started on: " + getAddress());
	}

	public void startServer() {
		super.start();
		System.out.println("WebSocket server is running...");
	}

	public void stopServer() throws InterruptedException {
		executor.shutdown();
		super.stop();
		System.out.println("WebSocket server stopped.");
	}
}