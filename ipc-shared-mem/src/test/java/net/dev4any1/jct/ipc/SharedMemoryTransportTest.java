package net.dev4any1.jct.ipc;

import net.dev4any1.jct.core.AbstractTransportTest;
import net.dev4any1.jct.core.Transport;

class SharedMemoryTransportTest extends AbstractTransportTest<SharedMemoryTransport.Server> {
	@Override
	protected Transport<SharedMemoryTransport.Server> transport() {
		return new SharedMemoryTransport();
	}
}
