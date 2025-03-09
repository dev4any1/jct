package net.dev4any1.jct.nanomessage;

import nanomsg.reqrep.RepSocket;

public class NanoMsgServer {
	public static void main(String[] args) {
		RepSocket server = new RepSocket();
		server.bind("tcp://*:5555");
		while (true) {
			byte[] received = server.recvBytes();
			String message = new String(received);
			System.out.println("Received: " + message);
			server.send(message.getBytes());
		}

	}
}