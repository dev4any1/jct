package net.dev4any1.jct.websockets;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.ByteBuffer;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.java_websocket.client.WebSocketClient;
import org.java_websocket.handshake.ServerHandshake;

import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.MultiThreadIoEventLoopGroup;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.channel.nio.NioIoHandler;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.codec.http.HttpObjectAggregator;
import io.netty.handler.codec.http.HttpServerCodec;
import io.netty.handler.codec.http.websocketx.BinaryWebSocketFrame;
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolHandler;
import net.dev4any1.jct.core.Transport;

/**
 * Binary WebSocket frames. The server is Netty; the client is Java-WebSocket.
 *
 * <p>
 * Java-WebSocket's own {@code WebSocketServer} was dropped: under sequential request/reply it
 * intermittently receives a message but never delivers its reply (reproduced with 1.5.3, 1.5.7
 * and 1.6.0, with both the Java-WebSocket client and the JDK {@code java.net.http} client).
 */
public class WebSocketTransport implements Transport<WebSocketTransport.Server> {
	static final int MAX_FRAME = 4 * 1024 * 1024;

	@Override
	public String id() {
		return "websockets";
	}

	@Override
	public String name() {
		return "WebSocket";
	}

	@Override
	public String description() {
		return "binary frames (client frames masked per RFC 6455): Netty 4.2 server, Java-WebSocket 1.6 client";
	}

	@Override
	public Server startServer() throws Exception {
		return new Server();
	}

	@Override
	public Client connect(Server server) throws Exception {
		Client client = new Client(new URI("ws://127.0.0.1:" + server.port + "/"));
		if (!client.connectBlocking(5, TimeUnit.SECONDS)) {
			throw new IOException("WebSocket connect failed");
		}
		return client;
	}

	public static class Server implements Transport.Server {
		private final EventLoopGroup group = new MultiThreadIoEventLoopGroup(1, NioIoHandler.newFactory());
		private final Channel channel;
		final int port;

		Server() throws InterruptedException {
			channel = new ServerBootstrap().group(group).channel(NioServerSocketChannel.class)
					.childOption(ChannelOption.TCP_NODELAY, true).childHandler(new ChannelInitializer<SocketChannel>() {
						@Override
						protected void initChannel(SocketChannel ch) {
							ch.pipeline().addLast(new HttpServerCodec(), new HttpObjectAggregator(65536),
									new WebSocketServerProtocolHandler("/", null, false, MAX_FRAME), new Echo());
						}
					}).bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0)).sync().channel();
			port = ((InetSocketAddress) channel.localAddress()).getPort();
		}

		@Override
		public void close() throws InterruptedException {
			channel.close().sync();
			group.shutdownGracefully(0, 1, TimeUnit.SECONDS).sync();
		}
	}

	static final class Echo extends SimpleChannelInboundHandler<BinaryWebSocketFrame> {
		@Override
		protected void channelRead0(ChannelHandlerContext ctx, BinaryWebSocketFrame frame) {
			ctx.writeAndFlush(new BinaryWebSocketFrame(frame.content().retain()));
		}
	}

	public static class Client extends WebSocketClient implements Transport.Client {
		private final BlockingQueue<byte[]> replies = new LinkedBlockingQueue<>();

		Client(URI uri) {
			super(uri);
			setTcpNoDelay(true);
		}

		@Override
		public byte[] call(byte[] request) throws Exception {
			send(request);
			byte[] reply = replies.poll(5, TimeUnit.SECONDS);
			if (reply == null) {
				throw new IOException("Timeout waiting for WebSocket reply");
			}
			return reply;
		}

		@Override
		public void onMessage(ByteBuffer bytes) {
			byte[] b = new byte[bytes.remaining()];
			bytes.get(b);
			replies.add(b);
		}

		@Override
		public void onMessage(String message) {
		}

		@Override
		public void onOpen(ServerHandshake handshake) {
		}

		@Override
		public void onClose(int code, String reason, boolean remote) {
		}

		@Override
		public void onError(Exception ex) {
		}
	}
}
