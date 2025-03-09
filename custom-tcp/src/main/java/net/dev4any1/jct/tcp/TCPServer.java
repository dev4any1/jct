package net.dev4any1.jct.tcp;

import java.io.Closeable;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

public class TCPServer implements Closeable {
	private int buf;
	private ServerSocket serverSocket;
	private Socket socket;
	private DataOutputStream out;
	private DataInputStream in;

	public TCPServer(int port, int buffer) throws Exception {
		this.buf = buffer;
		this.serverSocket = new ServerSocket(port);
	}

	public void acceptConnection() throws Exception {
		this.socket = serverSocket.accept();
		this.out = new DataOutputStream(socket.getOutputStream());
		this.in = new DataInputStream(socket.getInputStream());
	}

	public String receive() throws Exception {
		byte[] buffer = new byte[buf];
		int bytesRead = in.read(buffer);
		return new String(buffer, 0, bytesRead);
	}

	public void send(String text) throws IOException {
		out.write(text.getBytes());
	}

	public void close() throws IOException {
		if (socket != null && !socket.isClosed()) {
			socket.close();
		} else {
			System.out.println("socket is already " + ((socket != null) ? "closed." : "null."));
		}
		if (serverSocket != null && !serverSocket.isClosed()) {
			serverSocket.close();
		} else {
			System.out.println("serverSocket is already " + ((serverSocket != null) ? "closed." : "null."));
		}
	}
}