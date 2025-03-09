package net.dev4any1.jct.ipc;

import java.nio.ByteBuffer;

public class Server {

	public static void main(String[] args) {
		MemoryMappedFile mmf = MemoryMappedFile.mapExisting("shmem", 1024);
		ByteBuffer buffer = mmf.mapEntireFile();
		byte[] message = new byte[1024];
		buffer.get(message);
		buffer.put(message);
	}

}
