package gg.playit.tunnel;

import java.net.InetSocketAddress;
import java.util.List;

/** Where the traffic of one playit tunnel goes on this machine. */
public record TunnelRoute(Type type, InetSocketAddress target, List<String> domains) {
    public enum Type {
        MINECRAFT_JAVA,
        UDP,
        HTTPS,
        /** The tunnel is known, but nothing may receive its traffic. */
        BLOCKED
    }

    public static final TunnelRoute MINECRAFT_JAVA = new TunnelRoute(Type.MINECRAFT_JAVA, null, List.of());
    public static final TunnelRoute BLOCKED = new TunnelRoute(Type.BLOCKED, null, List.of());
}
