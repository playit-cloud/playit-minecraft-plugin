package gg.playit.services;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GeyserConfigTest {
    private static String config(String transport, String mode, String token, String endpoint) {
        return """
                # header
                bedrock:
                  # port: 1
                  address: 0.0.0.0
                  port: 19132
                  webrtc-port: 0
                  transport: %s
                  signaling:
                    mode: %s
                    advertise-addresses: []
                    builtin:
                      https:
                        token: wrong
                    nxs:
                      token: '%s'
                      endpoint: %s
                java:
                  port: 25565
                """.formatted(transport, mode, token, endpoint);
    }

    @Test
    void keepsRakNetOnItsPort() {
        var config = new GeyserConfig(config("raknet", "builtin", "", "https://example.com"));
        assertTrue(config.supportsNetherNet());
        assertFalse(config.usesOtherSignaling());
        assertEquals(19133, config.netherNetPort());

        config.configure("pnx1.1.abc");
        assertTrue(config.isConfiguredFor("pnx1.1.abc"));
        assertFalse(config.isConfiguredFor("pnx1.2.abc"));
        assertEquals(19133, config.netherNetPort());
        assertEquals(
                config("both", "hybrid", "pnx1.1.abc", GeyserConfig.ENDPOINT).replace("webrtc-port: 0", "webrtc-port: 19133"),
                config.toString()
        );
    }

    @Test
    void keepsBuiltinSignalingOfNetherNetServers() {
        var config = new GeyserConfig(config("nethernet", "builtin", "", "https://example.com"));
        assertEquals(19132, config.netherNetPort());
        config.configure("t");
        assertEquals(config("nethernet", "hybrid", "t", GeyserConfig.ENDPOINT), config.toString());
    }

    @Test
    void leavesOtherSignalingAccountsAlone() {
        assertTrue(new GeyserConfig(config("nethernet", "nxs", "mine", "https://example.com")).usesOtherSignaling());
    }

    @Test
    void detectsGeyserWithoutNetherNet() {
        assertFalse(new GeyserConfig("bedrock:\n  address: 0.0.0.0\n  port: 19132\nremote:\n  transport: x\n").supportsNetherNet());
    }

    @Test
    void keepsWindowsLineEndings() {
        var content = config("raknet", "nxs", "", "https://example.com").replace("\n", "\r\n");
        var config = new GeyserConfig(content);
        config.configure("t");
        assertTrue(config.isConfiguredFor("t"));
        assertEquals(content.split("\r\n").length, config.toString().split("\r\n").length);
        assertFalse(config.toString().replace("\r\n", "").contains("\n"));
    }
}
