package gg.playit.messages;

import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.*;

class UdpFlowTest {
    private static final String PAYLOAD = "aabbcc";
    /* src 1.2.3.4:1000, dst 147.185.221.1:2000, client server 7, tunnel 9, offset 0, no fragment */
    private static final String IP4 = "01020304" + "93b9dd01" + "03e8" + "07d0"
            + "0000000000000007" + "0000000000000009" + "0000" + "0000" + "5cb867cf78817399";
    private static final String IP6 = "20010db8000000000000000000000001" + "2602fbaf000000000000000000000002" + "03e8" + "07d0"
            + "0000000000000007" + "0000000000000009" + "0000" + "6cb667cf78817369";

    private static ByteBuffer bytes(String hex) {
        return ByteBuffer.wrap(HexFormat.of().parseHex(hex));
    }

    @Test
    void readsIp4AndSwapsAddressesInTheReply() {
        var flow = UdpFlow.fromTail(bytes(PAYLOAD + IP4));
        assertEquals("1.2.3.4", flow.src().getAddress().getHostAddress());
        assertEquals(1000, flow.src().getPort());
        assertEquals(2000, flow.dst().getPort());
        assertEquals(9, flow.tunnelId());
        assertEquals(40, flow.length());
        assertEquals("93b9dd01" + "01020304" + "07d0" + "03e8" + IP4.substring(24), HexFormat.of().formatHex(flow.replyFooter()));
    }

    @Test
    void readsIp6() {
        var flow = UdpFlow.fromTail(bytes(PAYLOAD + IP6));
        assertEquals(62, flow.length());
        assertEquals(7, flow.clientServerId());
        assertEquals(IP6.substring(32, 64) + IP6.substring(0, 32) + "07d0" + "03e8" + IP6.substring(72), HexFormat.of().formatHex(flow.replyFooter()));
    }

    @Test
    void ignoresFragmentsAndOtherPackets() {
        assertNull(UdpFlow.fromTail(bytes(PAYLOAD + IP4.substring(0, 60) + "0001" + "5cb867cf78817399")));
        assertNull(UdpFlow.fromTail(bytes(IP6.substring(20))));
        assertNull(UdpFlow.fromTail(bytes("00")));
        assertTrue(UdpFlow.isEstablished(bytes("d01fe6830ddce781")));
        assertFalse(UdpFlow.isEstablished(bytes(IP4)));
    }
}
