# Source schema for net.dev4any1.jct.capnp.EchoProto.
# The Java class is checked in (capnp/capnpc-java are native tools, not available from Maven).
# Regenerate with: capnp compile -ojava:src/main/java src/main/schema/echo.capnp
@0xd1f0b2c1a3e4f567;

using Java = import "/capnp/java.capnp";
$Java.package("net.dev4any1.jct.capnp");
$Java.outerClassname("EchoProto");

struct Message {
  id      @0 :UInt64;
  payload @1 :Data;
}
