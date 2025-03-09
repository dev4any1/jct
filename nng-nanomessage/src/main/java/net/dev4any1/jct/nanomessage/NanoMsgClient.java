package net.dev4any1.jct.nanomessage;

import nanomsg.reqrep.ReqSocket;

public class NanoMsgClient {
	public static void main(String[] args) {
		ReqSocket client = new ReqSocket();
		client.connect("tcp://localhost:5555");
		String message = "Hello, Nanomsg!";
		client.send(message.getBytes());
		byte[] response = client.recvBytes();
		System.out.println("Server echoed: " + new String(response));

	}
}