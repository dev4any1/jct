package net.dev4any1.jct.tcp;

import java.io.Closeable;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;

public class TCPClient implements Closeable {
	private int buf;
	private Socket socket;
	private DataOutputStream out;
	private DataInputStream in;

	public TCPClient(String address, int port, int buffer) throws Exception {
		this.buf = buffer;
		this.socket = new Socket(address, port);
		this.out = new DataOutputStream(socket.getOutputStream());
		this.in = new DataInputStream(socket.getInputStream());
	}

	public void send(String text) throws IOException {
		out.write(text.getBytes());
	}

	public String receive() throws Exception {
		byte[] buffer = new byte[buf];
		int bytesRead = in.read(buffer);
		return new String(buffer, 0, bytesRead);
	}

	public void close() throws IOException {
		if (socket != null && !socket.isClosed()) {
			socket.close();
		} else {
			System.out.println("socket is already " + ((socket != null) ? "closed." : "null."));
		}
	}
}