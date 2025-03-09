package net.dev4any1.jct.msgpack;

import java.net.ServerSocket;
import java.net.Socket;

public abstract class MessagePackPublisher {
    private ServerSocket serverSocket;
    private boolean running = false;

    public void init(int port) throws Exception {
        serverSocket = new ServerSocket(port);
        running = true;
        System.out.println("MessagePack Publisher running on port " + port + "...");
        new Thread(() -> {
            while (running) {
                try {
                    Socket socket = serverSocket.accept();
                    new Thread(() -> handleClient(socket)).start();
                } catch (Exception e) {
                    if (running) e.printStackTrace();
                }
            }
        }).start();
    }
    public abstract void handleClient(Socket socket);

    public void close() throws Exception {
        running = false;
        if (serverSocket != null && !serverSocket.isClosed()) {
            serverSocket.close();
        }
    }
}