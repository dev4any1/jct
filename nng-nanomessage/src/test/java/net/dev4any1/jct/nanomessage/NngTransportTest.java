package net.dev4any1.jct.nanomessage;

import net.dev4any1.jct.core.AbstractTransportTest;
import net.dev4any1.jct.core.Transport;

class NngTransportTest extends AbstractTransportTest<NngTransport.Server> {
	@Override
	protected Transport<NngTransport.Server> transport() {
		return new NngTransport();
	}
}
