package gg.playit.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import gg.playit.api.model.response.AgentRouting;
import java.net.InetAddress;
import java.util.List;
import org.junit.jupiter.api.Test;

class ChannelSetupIpv6Test {
    private static AgentRouting routing(boolean disableIp6) {
        return new AgentRouting("agent", List.of("192.0.2.10"), List.of("2001:db8::10"), disableIp6);
    }

    @Test
    void omitsIpv6TargetsWhenPlatformDoesNotSupportIpv6() throws Exception {
        var addresses = ChannelSetup.buildAddresses(routing(false), false);
        assertEquals(1, addresses.size());
        assertEquals(InetAddress.getByName("192.0.2.10"), addresses.get(0).getAddress());
    }

    @Test
    void usesIpv6TargetsBeforeIpv4WhenSupported() throws Exception {
        var addresses = ChannelSetup.buildAddresses(routing(false), true);
        assertEquals(2, addresses.size());
        assertEquals(InetAddress.getByName("2001:db8::10"), addresses.get(0).getAddress());
        assertEquals(InetAddress.getByName("192.0.2.10"), addresses.get(1).getAddress());
    }

    @Test
    void stillOmitsIpv6WhenServerDisablesIt() throws Exception {
        var addresses = ChannelSetup.buildAddresses(routing(true), true);
        assertEquals(1, addresses.size());
        assertEquals(InetAddress.getByName("192.0.2.10"), addresses.get(0).getAddress());
    }

    @Test
    void opensBoundSocketWhenIpv6IsUnsupported() throws Exception {
        try (var socket = ChannelSetup.openSocket(false)) {
            assertTrue(socket.isBound());
            assertTrue(socket.getLocalPort() > 0);
        }
    }
}
