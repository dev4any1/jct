package net.dev4any1.jct.tcp;

import net.dev4any1.jct.core.AbstractTransportTest;
import net.dev4any1.jct.core.Transport;

class TcpTransportTest extends AbstractTransportTest<TcpTransport.Server> {
	@Override
	protected Transport<TcpTransport.Server> transport() {
		return new TcpTransport();
	}
}
