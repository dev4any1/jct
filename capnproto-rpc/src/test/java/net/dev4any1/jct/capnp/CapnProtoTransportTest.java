package net.dev4any1.jct.capnp;

import net.dev4any1.jct.core.AbstractTransportTest;
import net.dev4any1.jct.core.Transport;

class CapnProtoTransportTest extends AbstractTransportTest<CapnProtoTransport.Server> {
	@Override
	protected Transport<CapnProtoTransport.Server> transport() {
		return new CapnProtoTransport();
	}
}
