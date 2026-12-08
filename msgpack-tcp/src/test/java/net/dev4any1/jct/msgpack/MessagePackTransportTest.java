package net.dev4any1.jct.msgpack;

import net.dev4any1.jct.core.AbstractTransportTest;
import net.dev4any1.jct.core.Transport;

class MessagePackTransportTest extends AbstractTransportTest<MessagePackTransport.Server> {
	@Override
	protected Transport<MessagePackTransport.Server> transport() {
		return new MessagePackTransport();
	}
}
