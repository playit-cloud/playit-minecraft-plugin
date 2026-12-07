package gg.playit.services;

import gg.playit.api.model.enums.TunnelType;

/** Another plugin on this server that can have its own tunnel. */
public enum Service {
    SIMPLE_VOICE_CHAT("simple-voice-chat", "voicechat", "Simple Voice Chat", TunnelType.McSimpleVoiceChat),
    GEYSER("geyser", "Geyser-Spigot", "Geyser", TunnelType.NetherNet),
    DYNMAP("dynmap", "dynmap", "Dynmap", TunnelType.Https),
    BLUEMAP("bluemap", "BlueMap", "BlueMap", TunnelType.Https),
    /* NuVotifier and its forks keep the name of the original plugin */
    VOTIFIER("votifier", "Votifier", "Votifier", null),
    VOTIFIER_PLUS("votifierplus", "VotifierPlus", "VotifierPlus", null),
    VOTE_SPEED("votespeed", "VoteSpeed", "VoteSpeed", null),
    JEX_VOTE("jexvote", "JExVote", "JExVote", null);

    /** Name in config.yml and commands, the agent tunnel type for voting services, and the service field value for HTTPS tunnels. */
    public final String id;
    public final String pluginName;
    /** Name shown to users, also the name of the tunnel. */
    public final String label;
    /** Null for services that use an agent-defined TCP tunnel type named after {@link #id}. */
    public final TunnelType tunnelType;

    Service(String id, String pluginName, String label, TunnelType tunnelType) {
        this.id = id;
        this.pluginName = pluginName;
        this.label = label;
        this.tunnelType = tunnelType;
    }

    public boolean isHttps() {
        return tunnelType == TunnelType.Https;
    }

    public boolean isTcp() {
        return tunnelType == null;
    }

    /** Tunnels of these services are made on the website rather than created by the plugin. */
    public boolean isCreatedOnWebsite() {
        return isHttps() || isTcp();
    }

    public boolean uses(String tunnelType, String agentTunnelType) {
        if (isTcp()) {
            return tunnelType == null && id.equals(agentTunnelType);
        }
        return agentTunnelType == null && this.tunnelType.getValue().equals(tunnelType);
    }

    public static Service fromId(String id) {
        for (var service : values()) {
            if (service.id.equals(id)) {
                return service;
            }
        }
        return null;
    }
}
