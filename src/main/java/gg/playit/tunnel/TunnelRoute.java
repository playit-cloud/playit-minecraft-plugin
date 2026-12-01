package gg.playit.tunnel;

import java.net.InetSocketAddress;
import java.util.List;

/** Where the traffic of one playit tunnel goes on this machine. */
public record TunnelRoute(Type type, InetSocketAddress target, List<String> domains, UdpEndpoint endpoint, boolean trustsLoopback,
                          boolean proxyProtocol) {
    /** UDP goes to the endpoint when there is one, and to the target while the endpoint is not running. */
    public static TunnelRoute udp(InetSocketAddress target, UdpEndpoint endpoint) {
        return new TunnelRoute(Type.UDP, target, List.of(), endpoint, false, false);
    }

    /** A server that takes PROXY protocol gets a header with the client's address. */
    public static TunnelRoute tcp(InetSocketAddress target, boolean proxyProtocol) {
        return new TunnelRoute(Type.TCP, target, List.of(), null, false, proxyProtocol);
    }

    /** A server that trusts loopback reads the client's address from headers only when connections come from 127.0.0.1. */
    public static TunnelRoute https(InetSocketAddress target, List<String> domains, boolean trustsLoopback) {
        return new TunnelRoute(Type.HTTPS, target, domains, null, trustsLoopback, false);
    }

    public enum Type {
        MINECRAFT_JAVA,
        UDP,
        HTTPS,
        TCP,
        /** The tunnel is known, but nothing may receive its traffic. */
        BLOCKED
    }

    public static final TunnelRoute MINECRAFT_JAVA = new TunnelRoute(Type.MINECRAFT_JAVA, null, List.of(), null, false, false);
    public static final TunnelRoute BLOCKED = new TunnelRoute(Type.BLOCKED, null, List.of(), null, false, false);
}
