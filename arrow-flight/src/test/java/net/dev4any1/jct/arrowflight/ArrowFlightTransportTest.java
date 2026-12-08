package net.dev4any1.jct.arrowflight;

import net.dev4any1.jct.core.AbstractTransportTest;
import net.dev4any1.jct.core.Transport;

class ArrowFlightTransportTest extends AbstractTransportTest<ArrowFlightTransport.Server> {
	@Override
	protected Transport<ArrowFlightTransport.Server> transport() {
		return new ArrowFlightTransport();
	}
}
