package net.dev4any1.jct.redis;

import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPubSub;

public class RedisSubscriber {

	private Jedis jedis;

	public RedisSubscriber connect(String host, int port) {
		jedis = new Jedis(host, port);
		return this;
	}

	public void subscribe(String channel, JedisPubSub jedisPubSub) {
		new Thread(() -> trySubscribe(channel, jedisPubSub)).start();
	}

	private void trySubscribe(String channel, JedisPubSub jedisPubSub) {
		try {
			jedis.subscribe(jedisPubSub, channel);
		} catch (Exception se) {
			if (!se.getMessage().equals("java.net.SocketException: Socket is closed"))
				throw se;
			else 
				System.out.println("haha");
		}
	}

	public void close() {
		if (jedis != null) {
			jedis.close();
		}
	}
}
