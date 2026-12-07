package gg.playit.services;

import com.fasterxml.jackson.databind.ObjectMapper;
import gg.playit.api.model.enums.PortType;
import gg.playit.api.model.response.AgentDefinedTunnelType;
import gg.playit.api.model.response.AgentPendingTunnelV1;
import gg.playit.api.model.response.AgentSchema;
import gg.playit.api.model.response.AgentTunnelAttr;
import gg.playit.api.model.response.AgentTunnelConfig;
import gg.playit.api.model.response.AgentTunnelV1;
import gg.playit.api.model.response.PortCountRule;
import gg.playit.services.TunnelAssigner.Tunnel;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static gg.playit.services.Service.*;
import static org.junit.jupiter.api.Assertions.*;

class TunnelAssignerTest {
    private static final Set<Service> ALL = EnumSet.allOf(Service.class);

    private static Tunnel https(String id, String name, Service chosen) {
        return new Tunnel(id, 1, name, "https", null, List.of("a.example.com"), null, null, chosen);
    }

    private static Tunnel agentType(String id, String name, String agentTunnelType) {
        return new Tunnel(id, 1, name, null, agentTunnelType, List.of("a:1"), null, null, null);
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
        var tunnel = new Tunnel("a", 1, "my voice", "mc-simple-voice-chat", null, List.of("a:1"), null, null, null);
        assertEquals("a", assigned(SIMPLE_VOICE_CHAT, Map.of(), EnumSet.of(SIMPLE_VOICE_CHAT), tunnel));
    }

    @Test
    void readsTheConfigFieldOnlyForHttpsServices() {
        assertEquals(DYNMAP, TunnelAssigner.chosenService(new AgentTunnelConfig(List.of(new AgentTunnelAttr("service", "dynmap")))));
        assertNull(TunnelAssigner.chosenService(new AgentTunnelConfig(List.of(new AgentTunnelAttr("service", "votifier")))));
        assertNull(TunnelAssigner.chosenService(new AgentTunnelConfig(List.of(new AgentTunnelAttr("service", "geyser")))));
        assertNull(TunnelAssigner.chosenService(new AgentTunnelConfig()));
    }

    @Test
    void agentDefinedVotingTunnelsMatchByAgentTunnelType() {
        var rawTcp = new Tunnel("a", 1, "Votifier", null, null, List.of("a:1"), null, null, null);
        var votifierPlus = agentType("b", "my votes", "votifierplus");
        var votifierPlusTwo = agentType("c", "Votifier", "votifierplus");

        assertNull(assigned(VOTIFIER, Map.of(VOTIFIER, "a"), EnumSet.of(VOTIFIER), rawTcp));
        assertEquals("b", assigned(VOTIFIER_PLUS, Map.of(), ALL, rawTcp, votifierPlus));
        assertEquals("c", assigned(VOTIFIER_PLUS, Map.of(VOTIFIER_PLUS, "c"), ALL, votifierPlus, votifierPlusTwo));
        assertNull(assigned(VOTIFIER, Map.of(), ALL, votifierPlusTwo));
        assertNull(assigned(BLUEMAP, Map.of(), ALL, agentType("d", "x", "bluemap")));

        assertTrue(VOTIFIER.uses(null, "votifier"));
        assertFalse(VOTIFIER.uses("votifier", null));
        assertFalse(VOTIFIER.uses(null, null));
        assertFalse(DYNMAP.uses("https", "votifier"));
    }

    @Test
    void agentSchemaDefinesAllVotingTunnelTypes() throws Exception {
        var mapper = new ObjectMapper();
        var schema = mapper.readValue(Path.of("build-scripts/agent-schema.json").toFile(), AgentSchema.class);

        assertTrue(Boolean.TRUE.equals(schema.only_explicit_schemas()));
        assertTrue(schema.schemas().stream().noneMatch(entry -> entry.tunnel_type().getClass().getSimpleName().equals("CustomTcp")));

        var expected = Set.of("votifier", "votifierplus", "votespeed", "jexvote");
        var actual = schema.agent_tunnel_types().stream().map(AgentDefinedTunnelType::name).collect(Collectors.toSet());
        assertEquals(expected, actual);

        for (var defined : schema.agent_tunnel_types()) {
            assertEquals(PortType.Tcp, defined.port_type());
            assertEquals(new PortCountRule.Fixed(1), defined.port_count());
            assertNotNull(defined.schema());
            assertTrue(defined.schema().fields().isEmpty());
            assertNotEquals(Boolean.FALSE, defined.allow_user_create());
        }
    }

    @Test
    void rundataTunnelsDeserializeAgentTunnelType() throws Exception {
        var mapper = new ObjectMapper();
        var tunnel = mapper.readValue("""
                {
                  "id": "00000000-0000-0000-0000-000000000001",
                  "internal_id": 42,
                  "name": "Votes",
                  "display_address": "example.playit.gg:1234",
                  "port_type": "tcp",
                  "port_count": 1,
                  "tunnel_type": null,
                  "agent_tunnel_type": "votifierplus",
                  "tunnel_type_display": "TCP",
                  "agent_config": { "fields": [] },
                  "disabled_reason": null
                }
                """, AgentTunnelV1.class);
        assertNull(tunnel.tunnel_type());
        assertEquals("votifierplus", tunnel.agent_tunnel_type());
        assertTrue(VOTIFIER_PLUS.uses(tunnel.tunnel_type(), tunnel.agent_tunnel_type()));

        var pending = mapper.readValue("""
                {
                  "id": "00000000-0000-0000-0000-000000000002",
                  "name": "Votes",
                  "tunnel_type": null,
                  "agent_tunnel_type": "jexvote",
                  "tunnel_type_display": "TCP",
                  "port_type": "tcp",
                  "port_count": 1,
                  "status_msg": "pending"
                }
                """, AgentPendingTunnelV1.class);
        assertEquals("jexvote", pending.agent_tunnel_type());
        assertTrue(JEX_VOTE.uses(pending.tunnel_type(), pending.agent_tunnel_type()));
    }

    @Test
    void trustsOnlyThePlayitAddress() {
        var empty = new ConfigLines("host: 0.0.0.0\n# c\nTrustedProxyIps: []\nport: 1\n");
        assertTrue(VotifierPlusConfig.addTrust(empty));
        assertEquals("host: 0.0.0.0\n# c\nTrustedProxyIps: [\"127.80.76.89\"]\nport: 1\n", empty.toString());
        assertFalse(VotifierPlusConfig.addTrust(empty));
        var used = new ConfigLines("TrustedProxyIps: ['10.0.0.1']\n");
        assertTrue(VotifierPlusConfig.addTrust(used));
        assertEquals("TrustedProxyIps: ['10.0.0.1', \"127.80.76.89\"]\n", used.toString());
        assertFalse(VotifierPlusConfig.addTrust(new ConfigLines("TrustedProxyIps:\n  - 10.0.0.1\n")));
        assertFalse(VotifierPlusConfig.addTrust(new ConfigLines("port: 1\n")));
    }
}
