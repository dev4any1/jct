// Equivalent of `flatc --java` output for src/main/schema/message.fbs (FlatBuffers 25.2.10).
package net.dev4any1.jct.flatbuffers.fbs;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import com.google.flatbuffers.Constants;
import com.google.flatbuffers.FlatBufferBuilder;
import com.google.flatbuffers.Table;

@SuppressWarnings("unused")
public final class Message extends Table {
	public static void ValidateVersion() {
		Constants.FLATBUFFERS_25_2_10();
	}

	public static Message getRootAsMessage(ByteBuffer _bb) {
		return getRootAsMessage(_bb, new Message());
	}

	public static Message getRootAsMessage(ByteBuffer _bb, Message obj) {
		_bb.order(ByteOrder.LITTLE_ENDIAN);
		return obj.__assign(_bb.getInt(_bb.position()) + _bb.position(), _bb);
	}

	public void __init(int _i, ByteBuffer _bb) {
		__reset(_i, _bb);
	}

	public Message __assign(int _i, ByteBuffer _bb) {
		__init(_i, _bb);
		return this;
	}

	/** {@code id:ulong} (Java has no unsigned long: same bits). */
	public long id() {
		int o = __offset(4);
		return o != 0 ? bb.getLong(o + bb_pos) : 0L;
	}

	public int payload(int j) {
		int o = __offset(6);
		return o != 0 ? bb.get(__vector(o) + j * 1) & 0xFF : 0;
	}

	public int payloadLength() {
		int o = __offset(6);
		return o != 0 ? __vector_len(o) : 0;
	}

	public ByteBuffer payloadAsByteBuffer() {
		return __vector_as_bytebuffer(6, 1);
	}

	public static int createMessage(FlatBufferBuilder builder, long id, int payloadOffset) {
		builder.startTable(2);
		Message.addId(builder, id);
		Message.addPayload(builder, payloadOffset);
		return Message.endMessage(builder);
	}

	public static void startMessage(FlatBufferBuilder builder) {
		builder.startTable(2);
	}

	public static void addId(FlatBufferBuilder builder, long id) {
		builder.addLong(0, id, 0L);
	}

	public static void addPayload(FlatBufferBuilder builder, int payloadOffset) {
		builder.addOffset(1, payloadOffset, 0);
	}

	public static int createPayloadVector(FlatBufferBuilder builder, byte[] data) {
		return builder.createByteVector(data);
	}

	public static int endMessage(FlatBufferBuilder builder) {
		return builder.endTable();
	}

	public static void finishMessageBuffer(FlatBufferBuilder builder, int offset) {
		builder.finish(offset);
	}
}
