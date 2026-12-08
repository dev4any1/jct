package net.dev4any1.jct.flatbuffers;

import net.dev4any1.jct.core.AbstractTransportTest;
import net.dev4any1.jct.core.Transport;

class FlatBuffersTransportTest extends AbstractTransportTest<FlatBuffersTransport.Server> {
	@Override
	protected Transport<FlatBuffersTransport.Server> transport() {
		return new FlatBuffersTransport();
	}
}
