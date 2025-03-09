package net.dev4any1.jct.zeromq;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.zeromq.SocketType;
import org.zeromq.ZContext;
import org.zeromq.ZMQ;

public class ZeroMQServer {

	private final ZContext context;
	private final ExecutorService executor;
	private ZMQ.Socket socket;

	public ZeroMQServer() {
		this.context = new ZContext();
		this.executor = Executors.newFixedThreadPool(10); // Thread pool for handling requests
	}

	public void start() {
		socket = context.createSocket(SocketType.REP);
		socket.bind("tcp://*:5555");
		System.out.println("ZeroMQ server started on tcp://*:5555");

		executor.submit(() -> {
			while (!Thread.currentThread().isInterrupted()) {
				String message = socket.recvStr();
				if (message != null) {
					//System.out.println("Received: " + message);
					socket.send(message); // Echo message back
				}
			}
		});
	}

	public void stop() {
		executor.shutdown();
		context.destroy();
		System.out.println("ZeroMQ server stopped.");
	}
}