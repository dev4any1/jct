# JCT: Java Communication Transports

Twelve ways for two Java endpoints to exchange messages, implemented against one interface and
benchmarked by one harness, with results collected into a single HTML report.

## Run

```bash
mvn clean install          # build, test and benchmark everything (~2 min), then write the report
open target/jct-report.html
```

Latest committed report: [view rendered](https://htmlpreview.github.io/?https://github.com/dev4any1/jct/blob/master/docs/benchmark-report.html)
([source](docs/benchmark-report.html)).

Tuning (plain `-D` options, forwarded to the test JVMs):

| Option            | Default   | Meaning                                       |
|-------------------|-----------|-----------------------------------------------|
| `jct.warmup`      | `10000`   | warm-up round trips per payload size          |
| `jct.iterations`  | `20000`   | timed round trips (per client)                |
| `jct.clients`     | `4`       | concurrent clients in the throughput phase    |
| `jct.payloads`    | `64,4096` | payload sizes in bytes                        |

One module: `mvn -pl zero-mq -am test`. Build only: `mvn clean install -DskipTests`.

Requirements: JDK 17+ (tested on 25), Maven 3.8+, Linux/macOS **x86_64** (the embedded
`redis-server` and the native QUIC/protoc artifacts are platform specific). No network services are
needed: every server is started by the test on loopback with an OS-assigned port.

## How every transport is measured

`jct-core` defines `Transport` (start a server, connect a client, `byte[] call(byte[])`). Every
module implements it and has a one-line test extending `AbstractTransportTest`, which runs:

1. **Correctness**: echoes payloads of 1 B to 64 KB and compares them byte for byte.
2. **Benchmark**, per payload size, in a fresh JVM (Surefire `reuseForks=false`):
   - JIT warm-up over all payload sizes first.
   - **Latency**: one client, sequential round trips, `nanoTime` per call, p50 to max.
   - **Throughput**: N clients in parallel, one connection each.
   - Every request carries its sequence number and every reply is verified, so a lost, crossed or
     corrupted message fails the build.

The `jct-report` module runs last and turns `target/jct-results/*.properties` into
`target/jct-report.html` (self-contained: inline SVG, works offline, light and dark).

## Modules

| Module            | Transport                                   | Notes |
|-------------------|---------------------------------------------|-------|
| `custom-tcp`      | `java.net.Socket`, length-prefixed frames   | baseline |
| `ipc-shared-mem`  | memory-mapped file, acquire/release flags   | busy-spin; data plane works cross-process |
| `zero-mq`         | ZeroMQ REQ/REP (JeroMQ, pure Java)          | |
| `nng-nanomessage` | nanomsg/NNG SP REQ/REP wire protocol        | pure-Java implementation; native libnng isn't on Maven |
| `websockets`      | binary WebSocket frames                     | Netty server, Java-WebSocket client (see below) |
| `redis-pub-sub`   | Redis PUBLISH/SUBSCRIBE request/reply       | embedded redis-server; 2 broker hops per call |
| `msgpack-tcp`     | MessagePack `[id, bin]` over TCP            | was `http3-msgpack`; no HTTP/3 was ever involved |
| `flatbuffers-rpc` | FlatBuffers table in TCP frames             | schema in `src/main/schema`; accessor class checked in |
| `capnproto-rpc`   | Cap'n Proto struct, standard stream framing | serialization only: capnproto-java has no released RPC |
| `grpc`            | gRPC unary call, protobuf, HTTP/2           | real Netty server (not in-process) |
| `arrow-flight`    | Arrow Flight `DoAction`                     | measures per-call overhead, not bulk columnar transfer |
| `quick-rpc`       | QUIC stream (Netty 4.2 + native quiche)     | TLS 1.3, self-signed certificate |

FlatBuffers and Cap'n Proto code generators are native tools, so their generated-style Java classes
are committed next to the schemas. Regenerate them with `flatc` / `capnpc-java` if the schema changes.

**WebSocket server:** Java-WebSocket's `WebSocketServer` intermittently receives a message and never
sends the reply under sequential request/reply. This was reproduced on 1.5.3, 1.5.7 and 1.6.0 with
two different clients. The server side therefore uses Netty.

## Reading the numbers

Client and server share one JVM and talk over loopback, so the results compare transport and
serialization overhead on this machine. They are not predictions of production network latency.
