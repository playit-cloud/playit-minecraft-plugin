package gg.playit.tunnel;

import java.net.InetSocketAddress;
import java.util.function.Consumer;

/** A service in this process that takes datagrams directly, with the address of the player who sent them. */
public interface UdpEndpoint {
    boolean isRunning();

    /** Returns false when the service is not running. Replies to the player go to the given consumer. */
    boolean receive(InetSocketAddress player, byte[] data, Consumer<byte[]> reply);
}
