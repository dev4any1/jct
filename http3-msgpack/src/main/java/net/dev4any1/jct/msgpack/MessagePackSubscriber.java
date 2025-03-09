package net.dev4any1.jct.msgpack;

import java.io.InputStream;
import java.net.Socket;

import org.msgpack.core.MessagePack;
import org.msgpack.core.MessageUnpacker;

public class MessagePackSubscriber {
	private Socket socket;
	private InputStream inputStream;
	private MessageUnpacker unpacker;

	public void init(String host, int port) throws Exception {
		socket = new Socket(host, port);
		inputStream = socket.getInputStream();
		unpacker = MessagePack.newDefaultUnpacker(inputStream);
	}

	public String subscribe() throws Exception {
		while (!unpacker.hasNext()) { 
			Thread.sleep(1);
		}
		return unpacker.unpackString();
	}

	public void close() throws Exception {
		if (unpacker != null)
			unpacker.close();
		if (inputStream != null)
			inputStream.close();
		if (socket != null)
			socket.close();
	}
}