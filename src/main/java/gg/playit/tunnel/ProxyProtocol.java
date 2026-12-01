package gg.playit.tunnel;

import java.net.InetSocketAddress;
import java.nio.ByteBuffer;

/** The PROXY protocol v2 header that tells a local server who connected through a TCP tunnel. */
public final class ProxyProtocol {
    /**
     * Connections that send the header come from this address, so servers can trust it alone. Other software that
     * forwards connections on this machine uses 127.0.0.1, trusting that would let its clients claim any address.
     */
    public static final String SOURCE = "127.80.76.89";

    private static final byte[] SIGNATURE = {0x0D, 0x0A, 0x0D, 0x0A, 0x00, 0x0D, 0x0A, 0x51, 0x55, 0x49, 0x54, 0x0A};
    private static final byte PROXY_V2 = 0x21;
    private static final byte TCP4 = 0x11;
    private static final byte TCP6 = 0x21;

    private ProxyProtocol() {}

    /** Both addresses have to be of the same IP version. */
    public static byte[] tcpHeader(InetSocketAddress client, InetSocketAddress tunnel) {
        var from = client.getAddress().getAddress();
        var to = tunnel.getAddress().getAddress();
        if (from.length != to.length) {
            throw new IllegalArgumentException("addresses of different IP versions");
        }

        int length = from.length * 2 + 4;
        var out = ByteBuffer.allocate(SIGNATURE.length + 4 + length);
        out.put(SIGNATURE);
        out.put(PROXY_V2);
        out.put(from.length == 4 ? TCP4 : TCP6);
        out.putShort((short) length);
        out.put(from);
        out.put(to);
        out.putShort((short) client.getPort());
        out.putShort((short) tunnel.getPort());
        return out.array();
    }
}
