package net.dev4any1.jct.redis;

import net.dev4any1.jct.core.AbstractTransportTest;
import net.dev4any1.jct.core.Transport;

class RedisTransportTest extends AbstractTransportTest<RedisTransport.Server> {
	@Override
	protected Transport<RedisTransport.Server> transport() {
		return new RedisTransport();
	}
}
