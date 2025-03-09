package net.dev4any1.jct.zeromq;

import java.util.concurrent.TimeUnit;

import org.zeromq.SocketType;
import org.zeromq.ZContext;
import org.zeromq.ZMQ;

public class ZeroMQClient {

	private final ZContext context;
	private ZMQ.Socket socket;

	public ZeroMQClient() {
		this.context = new ZContext();
	}

	public void connect() {
		socket = context.createSocket(SocketType.REQ);
		socket.connect("tcp://localhost:5555");
		System.out.println("Connected to ZeroMQ server at tcp://localhost:5555");
	}

	public String sendAndReceive(String message, long timeout, TimeUnit unit) {
		socket.send(message);
		socket.setReceiveTimeOut((int) unit.toMillis(timeout));
		String response = socket.recvStr();
		if (response == null) {
			throw new RuntimeException("Timeout waiting for response");
		}
		return response;
	}

	public void disconnect() {
		context.destroy();
		System.out.println("Disconnected from ZeroMQ server.");
	}
}