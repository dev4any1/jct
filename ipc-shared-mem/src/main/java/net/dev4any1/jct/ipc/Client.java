package net.dev4any1.jct.ipc;

import java.nio.ByteBuffer;

public class Client {
	public static void main (String... args) {
		MemoryMappedFile mmf = MemoryMappedFile.mapExisting("shmem", 1024);
		ByteBuffer buffer = mmf.mapEntireFile();
		buffer.put("Hello".getBytes());
		byte[] reply = new byte[1024];
		buffer.get(reply);
		System.out.println(new String(reply));
	}
}
