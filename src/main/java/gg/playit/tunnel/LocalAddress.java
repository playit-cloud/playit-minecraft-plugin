package gg.playit.tunnel;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.UnknownHostException;

/**
 * Gives every remote client its own 127.x.x.x source address, so local servers can tell clients apart
 * and do not treat them as a trusted proxy on 127.0.0.1.
 */
public final class LocalAddress {
    private LocalAddress() {}

    /** The address to bind to when connecting to target, or null to let the OS pick one. */
    public static InetSocketAddress bindFor(InetAddress client, InetSocketAddress target) {
        if (!target.getAddress().isLoopbackAddress() || target.getAddress().getAddress().length != 4) {
            return null;
        }

        int hash = 0;
        byte[] bytes = client.getAddress();
        for (int i = 0; i < bytes.length; i += 4) {
            int word = (bytes[i] & 0xff) << 24 | (bytes[i + 1] & 0xff) << 16 | (bytes[i + 2] & 0xff) << 8 | (bytes[i + 3] & 0xff);
            hash = mix(hash ^ word);
        }

        int low = hash & 0xffffff;
        /* 127.0.0.0, 127.0.0.1 and the broadcast address are taken */
        if (low < 2 || low == 0xffffff) {
            low = 2;
        }

        try {
            var ip = new byte[]{127, (byte) (low >> 16), (byte) (low >> 8), (byte) low};
            return new InetSocketAddress(InetAddress.getByAddress(ip), 0);
        } catch (UnknownHostException e) {
            return null;
        }
    }

    private static int mix(int v) {
        v = (v ^ (v >>> 16)) * 0x45d9f3b;
        v = (v ^ (v >>> 16)) * 0x45d9f3b;
        return v ^ (v >>> 16);
    }
}
