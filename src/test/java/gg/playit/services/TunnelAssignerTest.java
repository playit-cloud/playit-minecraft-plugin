package gg.playit.services;

import gg.playit.api.model.response.AgentTunnelAttr;
import gg.playit.api.model.response.AgentTunnelConfig;
import gg.playit.services.TunnelAssigner.Tunnel;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static gg.playit.services.Service.*;
import static org.junit.jupiter.api.Assertions.*;

class TunnelAssignerTest {
    private static final Set<Service> ALL = EnumSet.allOf(Service.class);

    private static Tunnel https(String id, String name, Service chosen) {
        return new Tunnel(id, 1, name, "https", List.of("a.example.com"), null, null, chosen);
    }

    private static String assigned(Service service, Map<Service, String> saved, Set<Service> installed, Tunnel... tunnels) {
        var tunnel = TunnelAssigner.assign(List.of(tunnels), saved, installed, ALL).get(service);
        return tunnel == null ? null : tunnel.id();
    }

    @Test
    void chosenServiceBeatsSavedIdAndName() {
        var tunnel = https("a", "Dynmap", BLUEMAP);
        assertEquals("a", assigned(BLUEMAP, Map.of(DYNMAP, "a"), ALL, tunnel));
        assertNull(assigned(DYNMAP, Map.of(DYNMAP, "a"), ALL, tunnel));
    }

    @Test
    void chosenServiceThatIsNotInstalledKeepsItsTunnel() {
        assertNull(assigned(DYNMAP, Map.of(), EnumSet.of(DYNMAP), https("a", "map", BLUEMAP)));
    }

    @Test
    void chosenTunnelBeatsAnAutomaticOne() {
        var tunnels = new Tunnel[]{https("a", "BlueMap", null), https("b", "map", BLUEMAP)};
        assertEquals("b", assigned(BLUEMAP, Map.of(BLUEMAP, "a"), ALL, tunnels));
    }

    @Test
    void savedIdDecidesBetweenChosenTunnels() {
        var tunnels = new Tunnel[]{https("a", "x", BLUEMAP), https("b", "y", BLUEMAP)};
        assertEquals("b", assigned(BLUEMAP, Map.of(BLUEMAP, "b"), ALL, tunnels));
        assertEquals("a", assigned(BLUEMAP, Map.of(), ALL, tunnels));
    }

    @Test
    void httpsTunnelsAreNeverPickedWithoutAChoice() {
        assertNull(assigned(BLUEMAP, Map.of(), EnumSet.of(BLUEMAP), https("a", "my site", null)));
        assertNull(assigned(BLUEMAP, Map.of(BLUEMAP, "a"), EnumSet.of(BLUEMAP), https("a", "BlueMap", null)));
    }

    @Test
    void otherTunnelsAreStillFound() {
        var tunnel = new Tunnel("a", 1, "my voice", "mc-simple-voice-chat", List.of("a:1"), null, null, null);
        assertEquals("a", assigned(SIMPLE_VOICE_CHAT, Map.of(), EnumSet.of(SIMPLE_VOICE_CHAT), tunnel));
    }

    @Test
    void readsTheConfigField() {
        assertEquals(DYNMAP, TunnelAssigner.chosenService(new AgentTunnelConfig(List.of(new AgentTunnelAttr("service", "dynmap")))));
        assertNull(TunnelAssigner.chosenService(new AgentTunnelConfig(List.of(new AgentTunnelAttr("service", "geyser")))));
        assertNull(TunnelAssigner.chosenService(new AgentTunnelConfig()));
    }
}
