package gg.playit.tunnel;

import gg.playit.messages.ControlFeedReader;
import gg.playit.messages.SocketAddr;
import io.netty.channel.nio.NioEventLoopGroup;
import org.junit.jupiter.api.Test;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.Arrays;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.*;

class UdpTunnelTest {
    private static final String FOOTER = "01020304" + "93b9dd01" + "03e8" + "07d0"
            + "0000000000000007" + "0000000000000009" + "0000" + "0000" + "5cb867cf78817399";

    @Test
    void relaysBothDirections() throws Exception {
        var loopback = InetAddress.getByName("127.0.0.1");
        var group = new NioEventLoopGroup(1);
        try (var server = new DatagramSocket(0, loopback); var service = new DatagramSocket(0, loopback)) {
            server.setSoTimeout(5_000);
            service.setSoTimeout(5_000);

            var route = TunnelRoute.udp(new InetSocketAddress(loopback, service.getLocalPort()), null);
            var tunnel = new UdpTunnel(group, id -> id == 9 ? route : null);
            assertTrue(tunnel.needsDetails());

            var address = new SocketAddr();
            address.ipBytes = loopback.getAddress();
            address.portNumber = (short) server.getLocalPort();
            tunnel.update(new ControlFeedReader.UdpChannelDetails(address, new byte[]{1, 2, 3}));

            var establish = receive(server);
            assertArrayEquals(new byte[]{1, 2, 3}, data(establish));

            /* the tunnel handles packets in order, so the client data also proves the confirmation was read */
            send(server, HexFormat.of().parseHex("d01fe6830ddce781"), establish);
            send(server, HexFormat.of().parseHex("aabb" + FOOTER), establish);
            var forwarded = receive(service);
            assertArrayEquals(new byte[]{(byte) 0xaa, (byte) 0xbb}, data(forwarded));
            assertFalse(tunnel.needsDetails());
            var player = TrueAddresses.lookup((InetSocketAddress) forwarded.getSocketAddress());
            assertEquals(new InetSocketAddress("1.2.3.4", 1000), player);

            send(service, new byte[]{(byte) 0xcc}, forwarded);
            var reply = HexFormat.of().formatHex(data(receive(server)));
            assertEquals("cc" + "93b9dd01" + "01020304" + "07d0" + "03e8" + FOOTER.substring(24), reply);

            tunnel.close();
        } finally {
            group.shutdownGracefully();
        }
    }

    private static DatagramPacket receive(DatagramSocket socket) throws Exception {
        var packet = new DatagramPacket(new byte[2048], 2048);
        socket.receive(packet);
        return packet;
    }

    private static byte[] data(DatagramPacket packet) {
        return Arrays.copyOf(packet.getData(), packet.getLength());
    }

    private static void send(DatagramSocket socket, byte[] data, DatagramPacket to) throws Exception {
        socket.send(new DatagramPacket(data, data.length, to.getSocketAddress()));
    }
}
