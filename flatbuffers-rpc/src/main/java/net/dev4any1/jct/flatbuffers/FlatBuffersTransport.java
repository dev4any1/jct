package net.dev4any1.jct.flatbuffers;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.nio.ByteBuffer;

import com.google.flatbuffers.FlatBufferBuilder;

import net.dev4any1.jct.core.Frames;
import net.dev4any1.jct.core.SocketServer;
import net.dev4any1.jct.core.Transport;
import net.dev4any1.jct.flatbuffers.fbs.Message;

/**
 * FlatBuffers {@code Message {id, payload}} tables in length-prefixed TCP frames. The server
 * reads each request through the generated accessor (zero-copy view), then builds a fresh reply
 * table, so both encode and decode are on the measured path.
 */
public class FlatBuffersTransport implements Transport<FlatBuffersTransport.Server> {

	@Override
	public String id() {
		return "flatbuffers";
	}

	@Override
	public String name() {
		return "FlatBuffers / TCP";
	}

	@Override
	public String description() {
		return "flatbuffers-java 25.2, Message{id, payload} table per frame, 4-byte length prefix, java.net.Socket";
	}

	@Override
	public Server startServer() throws IOException {
		return (Server) new Server().start();
	}

	@Override
	public Client connect(Server server) throws IOException {
		return new Client(server.newClientSocket());
	}

	static void writeMessage(FlatBufferBuilder fbb, DataOutputStream out, long id, ByteBuffer payload)
			throws IOException {
		fbb.clear();
		int vec = fbb.createByteVector(payload);
		Message.finishMessageBuffer(fbb, Message.createMessage(fbb, id, vec));
		ByteBuffer buf = fbb.dataBuffer(); // view of the finished bytes: position..limit
		Frames.write(out, buf.array(), buf.arrayOffset() + buf.position(), buf.remaining());
	}

	public static class Server extends SocketServer {
		Server() throws IOException {
		}

		@Override
		protected void handle(Socket socket) throws IOException {
			DataInputStream in = new DataInputStream(new BufferedInputStream(socket.getInputStream(), 65536));
			DataOutputStream out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream(), 65536));
			FlatBufferBuilder fbb = new FlatBufferBuilder(8192);
			Message request = new Message();
			byte[] frame;
			while ((frame = Frames.read(in)) != null) {
				Message.getRootAsMessage(ByteBuffer.wrap(frame), request);
				ByteBuffer payload = request.payloadAsByteBuffer();
				writeMessage(fbb, out, request.id(), payload == null ? ByteBuffer.allocate(0) : payload);
			}
		}
	}

	public static class Client implements Transport.Client {
		private final Socket socket;
		private final DataInputStream in;
		private final DataOutputStream out;
		private final FlatBufferBuilder fbb = new FlatBufferBuilder(8192);
		private final Message reply = new Message();
		private long nextId;

		Client(Socket socket) throws IOException {
			this.socket = socket;
			in = new DataInputStream(new BufferedInputStream(socket.getInputStream(), 65536));
			out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream(), 65536));
		}

		@Override
		public byte[] call(byte[] request) throws IOException {
			long id = nextId++;
			writeMessage(fbb, out, id, ByteBuffer.wrap(request));
			byte[] frame = Frames.read(in);
			if (frame == null) {
				throw new IOException("Server closed the connection");
			}
			Message.getRootAsMessage(ByteBuffer.wrap(frame), reply);
			if (reply.id() != id) {
				throw new IOException("Reply id " + reply.id() + " != request id " + id);
			}
			ByteBuffer payload = reply.payloadAsByteBuffer();
			byte[] result = new byte[payload == null ? 0 : payload.remaining()];
			if (payload != null) {
				payload.get(result);
			}
			return result;
		}

		@Override
		public void close() throws IOException {
			socket.close();
		}
	}
}
