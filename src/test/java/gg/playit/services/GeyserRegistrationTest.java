package gg.playit.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class GeyserRegistrationTest {
    @TempDir
    Path geyser;

    private void write(String token, String serviceId) throws IOException {
        Files.writeString(geyser.resolve("config.yml"), """
                bedrock:
                  port: 19132
                  webrtc-port: 19133
                  transport: both
                  signaling:
                    mode: hybrid
                    nxs:
                      token: '%s'
                      endpoint: https://nethernet.playit.gg
                """.formatted(token));
        var state = geyser.resolve("nethernet/provider-state");
        Files.createDirectories(state);
        Files.writeString(state.resolve("provider-state.json"),
                "{\"provider\":\"https://nethernet.playit.gg\",\"registration\":{\"serviceId\":\"%s\",\"instanceId\":\"ins_x\"}}".formatted(serviceId));
    }

    private boolean hasRegistration() {
        return Files.exists(geyser.resolve("nethernet/provider-state/provider-state.json"));
    }

    @Test
    void readsTunnelOfToken() {
        assertEquals(42, GeyserRegistration.tokenTunnel("pnx1.42.c2VjcmV0"));
        assertEquals(-1, GeyserRegistration.tokenTunnel("other-token"));
        assertEquals(-1, GeyserRegistration.tokenTunnel(""));
    }

    @Test
    void keepsRegistrationOfSameTunnel() throws IOException {
        write("pnx1.42.c2VjcmV0", "tun_42");
        assertEquals(42, GeyserRegistration.registeredTunnel(geyser));
        assertFalse(GeyserRegistration.isStale(geyser, "pnx1.42.c2VjcmV0"));

        GeyserRegistration.forgetStale(geyser);
        assertTrue(hasRegistration());
    }

    @Test
    void movesRegistrationOfReplacedTunnel() throws IOException {
        write("pnx1.43.c2VjcmV0", "tun_42");
        assertTrue(GeyserRegistration.isStale(geyser, "pnx1.43.c2VjcmV0"));

        GeyserRegistration.forgetStale(geyser);
        assertFalse(hasRegistration());
        assertTrue(Files.exists(geyser.resolve("nethernet/provider-state/provider-state.json.before-playit")));
        assertFalse(GeyserRegistration.isStale(geyser, "pnx1.43.c2VjcmV0"));
    }

    @Test
    void leavesRegistrationWhileNetherNetRuns() throws IOException {
        write("pnx1.43.c2VjcmV0", "tun_42");
        try (var channel = java.nio.channels.FileChannel.open(geyser.resolve("nethernet/provider-state/provider.lock"),
                java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.WRITE);
             var lock = channel.lock()) {
            GeyserRegistration.forgetStale(geyser);
        }
        assertTrue(hasRegistration());
    }

    @Test
    void ignoresMissingRegistration() {
        assertEquals(-1, GeyserRegistration.registeredTunnel(geyser));
        assertFalse(GeyserRegistration.isStale(geyser, "pnx1.43.c2VjcmV0"));
    }
}
