package net.dev4any1.jct.quic;

import net.dev4any1.jct.core.AbstractTransportTest;
import net.dev4any1.jct.core.Transport;

class QuicTransportTest extends AbstractTransportTest<QuicTransport.Server> {
	@Override
	protected Transport<QuicTransport.Server> transport() {
		return new QuicTransport();
	}
}
