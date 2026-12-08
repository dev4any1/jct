package net.dev4any1.jct.core;

/**
 * A request/reply transport under test. Every module implements exactly one of these, and the
 * shared {@link Benchmark} drives all of them in the same way: the client sends a byte payload,
 * the server sends the same bytes back.
 *
 * @param <S> the module's server handle, passed back to {@link #connect} so clients can find it
 */
public interface Transport<S extends Transport.Server> {

	/** Short stable identifier, used in file names, e.g. {@code zeromq}. */
	String id();

	/** Display name, e.g. {@code ZeroMQ (JeroMQ)}. */
	String name();

	/** One line: library, wire format and pattern actually exercised. */
	String description();

	/** Starts a server bound to loopback on an OS-assigned port (or equivalent). */
	S startServer() throws Exception;

	/** Opens a new, independent client connection to the server. */
	Client connect(S server) throws Exception;

	interface Server extends AutoCloseable {
	}

	interface Client extends AutoCloseable {
		/** Sends {@code request} and blocks until the echoed reply arrives. */
		byte[] call(byte[] request) throws Exception;
	}
}
