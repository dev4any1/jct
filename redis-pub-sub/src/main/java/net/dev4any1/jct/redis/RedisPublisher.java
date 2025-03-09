package net.dev4any1.jct.redis;

import redis.clients.jedis.Jedis;

public class RedisPublisher {

    private Jedis jedis;

    public RedisPublisher connect(String host, int port) {
        jedis = new Jedis(host, port);
        return this;
    }

    public void publish(String channel, String message) {
        jedis.publish(channel, message);
    }

    public void close() {
        if (jedis != null) {
            jedis.close();
        }
    }
}