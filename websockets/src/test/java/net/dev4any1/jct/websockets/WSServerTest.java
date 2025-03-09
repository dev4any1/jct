package net.dev4any1.jct.websockets;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.InetSocketAddress;
import java.net.URI;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class WSServerTest {

    private WSServer server;
    private WSClient client;

    @BeforeEach
    void setUp() throws Exception {
        server = new WSServer(new InetSocketAddress("localhost", 8080));
        server.startServer();

        client = new WSClient(new URI("ws://localhost:8080"));
        client.connectBlocking();
    }

    @AfterEach
    void tearDown() throws Exception {
        client.disconnect();
        server.stopServer();
    }

    @Test
    void testSingleMessage() throws Exception {
        String response = client.sendAndReceive("Hello", 1, TimeUnit.SECONDS);
        assertEquals("Echo: Hello", response);
    }
}