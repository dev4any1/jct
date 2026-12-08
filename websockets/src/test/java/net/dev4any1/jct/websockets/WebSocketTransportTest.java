package net.dev4any1.jct.websockets;

import net.dev4any1.jct.core.AbstractTransportTest;
import net.dev4any1.jct.core.Transport;

class WebSocketTransportTest extends AbstractTransportTest<WebSocketTransport.Server> {
	@Override
	protected Transport<WebSocketTransport.Server> transport() {
		return new WebSocketTransport();
	}
}
