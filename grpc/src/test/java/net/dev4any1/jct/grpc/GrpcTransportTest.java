package net.dev4any1.jct.grpc;

import net.dev4any1.jct.core.AbstractTransportTest;
import net.dev4any1.jct.core.Transport;

class GrpcTransportTest extends AbstractTransportTest<GrpcTransport.Server> {
	@Override
	protected Transport<GrpcTransport.Server> transport() {
		return new GrpcTransport();
	}
}
