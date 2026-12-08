package net.dev4any1.jct.quic;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import io.netty.bootstrap.Bootstrap;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.MultiThreadIoEventLoopGroup;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.channel.nio.NioIoHandler;
import io.netty.channel.socket.nio.NioDatagramChannel;
import io.netty.handler.codec.LengthFieldBasedFrameDecoder;
import io.netty.handler.codec.quic.InsecureQuicTokenHandler;
import io.netty.handler.codec.quic.QuicChannel;
import io.netty.handler.codec.quic.QuicClientCodecBuilder;
import io.netty.handler.codec.quic.QuicServerCodecBuilder;
import io.netty.handler.codec.quic.QuicSslContext;
import io.netty.handler.codec.quic.QuicSslContextBuilder;
import io.netty.handler.codec.quic.QuicStreamChannel;
import io.netty.handler.codec.quic.QuicStreamType;
import io.netty.handler.ssl.util.InsecureTrustManagerFactory;
import io.netty.handler.ssl.util.SelfSignedCertificate;
import net.dev4any1.jct.core.Transport;

/**
 * QUIC over UDP loopback (Netty 4.2 codec + native quiche, TLS 1.3). Each client opens one QUIC
 * connection and one bidirectional stream, and sends 4-byte length-prefixed frames on it; the
 * server echoes each complete frame back on the same stream.
 */
public class QuicTransport implements Transport<QuicTransport.Server> {
	static final String ALPN = "jct-echo";
	static final int MAX_FRAME = 64 * 1024 * 1024;
	static final long MAX_DATA = 64L * 1024 * 1024;

	@Override
	public String id() {
		return "quic";
	}

	@Override
	public String name() {
		return "QUIC (Netty/quiche)";
	}

	@Override
	public String description() {
		return "Netty 4.2 QUIC codec + native quiche, TLS 1.3, one bidirectional stream, length-prefixed frames";
	}

	@Override
	public Server startServer() throws Exception {
		return new Server();
	}

	@Override
	public Client connect(Server server) throws Exception {
		return new Client(server.port);
	}

	private static EventLoopGroup newGroup() {
		return new MultiThreadIoEventLoopGroup(1, NioIoHandler.newFactory());
	}

	/** Splits the stream into frames, keeping the 4-byte length header. */
	private static LengthFieldBasedFrameDecoder frameDecoder(int stripHeader) {
		return new LengthFieldBasedFrameDecoder(MAX_FRAME + 4, 0, 4, 0, stripHeader);
	}

	public static class Server implements Transport.Server {
		private final EventLoopGroup group = newGroup();
		private final Channel channel;
		final int port;

		Server() throws Exception {
			SelfSignedCertificate cert = new SelfSignedCertificate("localhost");
			QuicSslContext ssl = QuicSslContextBuilder.forServer(cert.key(), null, cert.cert())
					.applicationProtocols(ALPN).build();
			ChannelHandler codec = new QuicServerCodecBuilder().sslContext(ssl).maxIdleTimeout(30, TimeUnit.SECONDS)
					.initialMaxData(MAX_DATA).initialMaxStreamDataBidirectionalLocal(MAX_DATA)
					.initialMaxStreamDataBidirectionalRemote(MAX_DATA).initialMaxStreamsBidirectional(100)
					.tokenHandler(InsecureQuicTokenHandler.INSTANCE)
					// shared by every connection, so it must be @Sharable (ChannelInitializer is)
					.handler(new ChannelInitializer<QuicChannel>() {
						@Override
						protected void initChannel(QuicChannel ch) {
						}
					})
					.streamHandler(new ChannelInitializer<QuicStreamChannel>() {
						@Override
						protected void initChannel(QuicStreamChannel ch) {
							ch.pipeline().addLast(frameDecoder(0), new SimpleChannelInboundHandler<ByteBuf>() {
								@Override
								protected void channelRead0(ChannelHandlerContext ctx, ByteBuf frame) {
									ctx.writeAndFlush(frame.retain()); // header included: echo as-is
								}
							});
						}
					}).build();
			channel = new Bootstrap().group(group).channel(NioDatagramChannel.class).handler(codec)
					.bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0)).sync().channel();
			port = ((InetSocketAddress) channel.localAddress()).getPort();
		}

		@Override
		public void close() throws InterruptedException {
			channel.close().sync();
			group.shutdownGracefully(0, 1, TimeUnit.SECONDS).sync();
		}
	}

	public static class Client implements Transport.Client {
		private final EventLoopGroup group = newGroup();
		private final Channel udp;
		private final QuicChannel quic;
		private final QuicStreamChannel stream;
		private final BlockingQueue<byte[]> replies = new LinkedBlockingQueue<>();

		Client(int port) throws Exception {
			QuicSslContext ssl = QuicSslContextBuilder.forClient().trustManager(InsecureTrustManagerFactory.INSTANCE)
					.applicationProtocols(ALPN).build();
			ChannelHandler codec = new QuicClientCodecBuilder().sslContext(ssl).maxIdleTimeout(30, TimeUnit.SECONDS)
					.initialMaxData(MAX_DATA).initialMaxStreamDataBidirectionalLocal(MAX_DATA)
					.initialMaxStreamDataBidirectionalRemote(MAX_DATA).build();
			udp = new Bootstrap().group(group).channel(NioDatagramChannel.class).handler(codec)
					.bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0)).sync().channel();
			quic = QuicChannel.newBootstrap(udp).streamHandler(new ChannelInboundHandlerAdapter())
					.remoteAddress(new InetSocketAddress(InetAddress.getLoopbackAddress(), port)).connect()
					.get(5, TimeUnit.SECONDS);
			stream = quic.createStream(QuicStreamType.BIDIRECTIONAL, new ChannelInitializer<QuicStreamChannel>() {
				@Override
				protected void initChannel(QuicStreamChannel ch) {
					ch.pipeline().addLast(frameDecoder(4), new SimpleChannelInboundHandler<ByteBuf>() {
						@Override
						protected void channelRead0(ChannelHandlerContext ctx, ByteBuf frame) {
							replies.add(ByteBufUtil.getBytes(frame));
						}
					});
				}
			}).get(5, TimeUnit.SECONDS);
		}

		@Override
		public byte[] call(byte[] request) throws Exception {
			ByteBuf buf = stream.alloc().buffer(4 + request.length).writeInt(request.length).writeBytes(request);
			stream.writeAndFlush(buf);
			byte[] reply = replies.poll(5, TimeUnit.SECONDS);
			if (reply == null) {
				throw new IOException("Timeout waiting for QUIC reply");
			}
			return reply;
		}

		@Override
		public void close() throws InterruptedException {
			stream.close().sync();
			quic.close().sync();
			udp.close().sync();
			group.shutdownGracefully(0, 1, TimeUnit.SECONDS).sync();
		}
	}
}
