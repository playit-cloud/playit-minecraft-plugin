package gg.playit.tunnel;

import java.net.InetSocketAddress;
import java.util.concurrent.ConcurrentHashMap;

/** Maps the local sockets that relay UDP to the players they relay for. */
public final class TrueAddresses {
    private static final ConcurrentHashMap<InetSocketAddress, InetSocketAddress> players = new ConcurrentHashMap<>();

    private TrueAddresses() {}

    /** The player behind a local address, or null when it is not one of our sockets. */
    public static InetSocketAddress lookup(InetSocketAddress local) {
        return players.get(local);
    }

    static void add(InetSocketAddress local, InetSocketAddress player) {
        players.put(local, player);
    }

    static void remove(InetSocketAddress local, InetSocketAddress player) {
        players.remove(local, player);
    }
}
