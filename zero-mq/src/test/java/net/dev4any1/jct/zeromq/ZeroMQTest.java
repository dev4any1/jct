package net.dev4any1.jct.zeromq;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ZeroMQTest {

    private ZeroMQServer server;
    private ZeroMQClient client;

    @BeforeEach
    void setUp() {
        server = new ZeroMQServer();
        server.start();

        client = new ZeroMQClient();
        client.connect();
    }

    @AfterEach
    void tearDown() {
        client.disconnect();
        server.stop();
    }

    @Test
    void testSingleMessage() {
        String response = client.sendAndReceive("Hello", 1, TimeUnit.SECONDS);
        assertEquals("Hello", response);
    }
}