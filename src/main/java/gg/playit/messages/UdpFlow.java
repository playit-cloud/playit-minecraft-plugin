package gg.playit.messages;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.UnknownHostException;
import java.nio.ByteBuffer;

/** The footer at the end of every datagram on the UDP channel, says which client and tunnel it belongs to. */
public record UdpFlow(
        InetSocketAddress src,
        InetSocketAddress dst,
        long clientServerId,
        long tunnelId,
        int portOffset,
        int length
) {
    private static final long FOOTER_IP4 = 0x5cb867cf78817399L;
    private static final long FOOTER_IP6 = 0x6cb667cf78817369L;
    private static final long ESTABLISHED = 0xd01fe6830ddce781L;

    private static final int IP4_LENGTH = 40;
    private static final int IP6_LENGTH = 62;

    public static boolean isEstablished(ByteBuffer packet) {
        return 8 <= packet.remaining() && packet.getLong(packet.limit() - 8) == ESTABLISHED;
    }

    /** Returns null for anything that is not a complete client datagram with a tunnel id. */
    public static UdpFlow fromTail(ByteBuffer packet) {
        if (packet.remaining() < IP4_LENGTH) {
            return null;
        }

        long footerId = packet.getLong(packet.limit() - 8);
        int ipLength;
        int length;

        if (footerId == FOOTER_IP4) {
            /* a non-zero packet id marks an IP fragment, which cannot be delivered on its own */
            if (packet.getShort(packet.limit() - 10) != 0) {
                return null;
            }
            ipLength = 4;
            length = IP4_LENGTH;
        } else if (footerId == FOOTER_IP6 && IP6_LENGTH <= packet.remaining()) {
            ipLength = 16;
            length = IP6_LENGTH;
        } else {
            return null;
        }

        var in = packet.duplicate();
        in.position(packet.limit() - length);

        var src = new byte[ipLength];
        var dst = new byte[ipLength];
        in.get(src);
        in.get(dst);

        try {
            return new UdpFlow(
                    new InetSocketAddress(InetAddress.getByAddress(src), Short.toUnsignedInt(in.getShort())),
                    new InetSocketAddress(InetAddress.getByAddress(dst), Short.toUnsignedInt(in.getShort())),
                    in.getLong(),
                    in.getLong(),
                    Short.toUnsignedInt(in.getShort()),
                    length
            );
        } catch (UnknownHostException e) {
            return null;
        }
    }

    /** The footer for a datagram going back to the client. */
    public byte[] replyFooter() {
        var out = ByteBuffer.allocate(length);
        out.put(dst.getAddress().getAddress());
        out.put(src.getAddress().getAddress());
        out.putShort((short) dst.getPort());
        out.putShort((short) src.getPort());
        out.putLong(clientServerId);
        out.putLong(tunnelId);
        out.putShort((short) portOffset);
        if (length == IP4_LENGTH) {
            out.putShort((short) 0);
            out.putLong(FOOTER_IP4);
        } else {
            out.putLong(FOOTER_IP6);
        }
        return out.array();
    }
}
