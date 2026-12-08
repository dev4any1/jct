package net.dev4any1.jct.core;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;

/** Length-prefixed framing (4-byte big-endian length + body) for stream sockets. */
public final class Frames {
	public static final int MAX_FRAME = 64 * 1024 * 1024;

	private Frames() {
	}

	public static void write(DataOutputStream out, byte[] body) throws IOException {
		write(out, body, 0, body.length);
	}

	public static void write(DataOutputStream out, byte[] body, int off, int len) throws IOException {
		out.writeInt(len);
		out.write(body, off, len);
		out.flush();
	}

	/** @return the next frame, or {@code null} on a clean end of stream */
	public static byte[] read(DataInputStream in) throws IOException {
		int len;
		try {
			len = in.readInt();
		} catch (EOFException e) {
			return null;
		}
		if (len < 0 || len > MAX_FRAME) {
			throw new IOException("Bad frame length " + len);
		}
		byte[] body = new byte[len];
		in.readFully(body);
		return body;
	}
}
