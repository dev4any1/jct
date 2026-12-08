// Equivalent of `capnpc-java` output for src/main/schema/echo.capnp (capnproto-java runtime 0.1.16).
package net.dev4any1.jct.capnp;

public final class EchoProto {
	private EchoProto() {
	}

	public static class Message {
		/** One data word (id), one pointer (payload). */
		public static final org.capnproto.StructSize STRUCT_SIZE = new org.capnproto.StructSize((short) 1, (short) 1);

		public static final class Factory extends org.capnproto.StructFactory<Builder, Reader> {
			public Factory() {
			}

			@Override
			public final Reader constructReader(org.capnproto.SegmentReader segment, int data, int pointers,
					int dataSize, short pointerCount, int nestingLimit) {
				return new Reader(segment, data, pointers, dataSize, pointerCount, nestingLimit);
			}

			@Override
			public final Builder constructBuilder(org.capnproto.SegmentBuilder segment, int data, int pointers,
					int dataSize, short pointerCount) {
				return new Builder(segment, data, pointers, dataSize, pointerCount);
			}

			@Override
			public final org.capnproto.StructSize structSize() {
				return Message.STRUCT_SIZE;
			}

			@Override
			public final Reader asReader(Builder builder) {
				return builder.asReader();
			}
		}

		public static final Factory factory = new Factory();

		public static final class Builder extends org.capnproto.StructBuilder {
			Builder(org.capnproto.SegmentBuilder segment, int data, int pointers, int dataSize, short pointerCount) {
				super(segment, data, pointers, dataSize, pointerCount);
			}

			public final Reader asReader() {
				return new Reader(segment, data, pointers, dataSize, pointerCount, 0x7fffffff);
			}

			public final long getId() {
				return _getLongField(0);
			}

			public final void setId(long value) {
				_setLongField(0, value);
			}

			public final boolean hasPayload() {
				return !_pointerFieldIsNull(0);
			}

			public final void setPayload(org.capnproto.Data.Reader value) {
				_setPointerField(org.capnproto.Data.factory, 0, value);
			}

			public final void setPayload(byte[] value) {
				_setPointerField(org.capnproto.Data.factory, 0, new org.capnproto.Data.Reader(value));
			}
		}

		public static final class Reader extends org.capnproto.StructReader {
			Reader(org.capnproto.SegmentReader segment, int data, int pointers, int dataSize, short pointerCount,
					int nestingLimit) {
				super(segment, data, pointers, dataSize, pointerCount, nestingLimit);
			}

			public final long getId() {
				return _getLongField(0);
			}

			public boolean hasPayload() {
				return !_pointerFieldIsNull(0);
			}

			public org.capnproto.Data.Reader getPayload() {
				return _getPointerField(org.capnproto.Data.factory, 0, null, 0, 0);
			}
		}
	}
}
