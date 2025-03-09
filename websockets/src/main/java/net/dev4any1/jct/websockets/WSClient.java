package net.dev4any1.jct.websockets;

import java.net.URI;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.java_websocket.client.WebSocketClient;
import org.java_websocket.handshake.ServerHandshake;

public class WSClient extends WebSocketClient {

    private final BlockingQueue<String> responseQueue = new LinkedBlockingQueue<>();

    public WSClient(URI serverUri) {
        super(serverUri);
    }

    @Override
    public void onOpen(ServerHandshake handshake) {
        System.out.println("Connected to server");
    }

    @Override
    public void onMessage(String message) {
        responseQueue.offer(message); // Add the response to the queue
    }

    @Override
    public void onClose(int code, String reason, boolean remote) {
        System.out.println("Disconnected from server: " + reason);
    }

    @Override
    public void onError(Exception ex) {
        System.err.println("Error: " + ex.getMessage());
    }

    public boolean connectBlocking() throws InterruptedException {
        return super.connectBlocking();
    }

    public void disconnect() throws InterruptedException {
        super.close();
    }

    public String sendAndReceive(String message, long timeout, TimeUnit unit) throws InterruptedException {
        send(message); // Send the message to the server
        String response = responseQueue.poll(timeout, unit); // Wait for the response
        if (response == null) {
            throw new RuntimeException("Timeout waiting for response");
        }
        return response;
    }
}