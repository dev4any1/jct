package net.dev4any1.jct.nanomessage;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * nanomsg / NNG Scalability Protocols over TCP (sp-tcp-mapping-01, sp-request-reply-01).
 *
 * <pre>
 * handshake: 0x00 'S' 'P' 0x00, protocol id (u16 BE), reserved (u16 = 0)   -- sent by both peers
 * message:   size (u64 BE), body
 * REQ body:  request id (u32 BE, top bit set) + payload; REP echoes the id header back
 * </pre>
 */
final class SpProtocol {
	static final int REQ = 0x30; // 3 << 4
	static final int REP = 0x31;
	static final long MAX_MESSAGE = 64L * 1024 * 1024;

	private SpProtocol() {
	}

	static void handshake(DataInputStream in, DataOutputStream out, int self, int expectedPeer) throws IOException {
		out.write(new byte[] { 0x00, 'S', 'P', 0x00 });
		out.writeShort(self);
		out.writeShort(0);
		out.flush();
		byte[] hdr = new byte[4];
		in.readFully(hdr);
		int peer = in.readUnsignedShort();
		in.readUnsignedShort();
		if (hdr[0] != 0 || hdr[1] != 'S' || hdr[2] != 'P' || hdr[3] != 0) {
			throw new IOException("Not an SP peer");
		}
		if (peer != expectedPeer) {
			throw new IOException("Peer protocol 0x" + Integer.toHexString(peer) + ", expected 0x"
					+ Integer.toHexString(expectedPeer));
		}
	}

	static void send(DataOutputStream out, int header, byte[] payload) throws IOException {
		out.writeLong(4L + payload.length);
		out.writeInt(header);
		out.write(payload);
		out.flush();
	}

	/** A received message split into its 4-byte backtrace header and payload; null on EOF. */
	record Message(int header, byte[] payload) {
	}

	static Message receive(DataInputStream in) throws IOException {
		long size;
		try {
			size = in.readLong();
		} catch (java.io.EOFException e) {
			return null;
		}
		if (size < 4 || size > MAX_MESSAGE) {
			throw new IOException("Bad SP message size " + size);
		}
		int header = in.readInt();
		if ((header & 0x80000000) == 0) {
			// multi-hop backtraces only occur behind devices, never on a direct REQ/REP pair
			throw new IOException("Unsupported multi-hop backtrace");
		}
		byte[] payload = new byte[(int) size - 4];
		in.readFully(payload);
		return new Message(header, payload);
	}
}
