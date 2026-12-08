package net.dev4any1.jct.zeromq;

import net.dev4any1.jct.core.AbstractTransportTest;
import net.dev4any1.jct.core.Transport;

class ZeroMQTransportTest extends AbstractTransportTest<ZeroMQTransport.Server> {
	@Override
	protected Transport<ZeroMQTransport.Server> transport() {
		return new ZeroMQTransport();
	}
}
