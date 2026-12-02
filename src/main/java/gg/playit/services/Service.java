package gg.playit.services;

import gg.playit.api.model.enums.PortType;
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

    private static final String CUSTOM_TCP = "custom-tcp";

    /** Name in config.yml and commands, and the value of the service field of a tunnel. */
    public final String id;
    public final String pluginName;
    /** Name shown to users, also the name of the tunnel. */
    public final String label;
    /** Null for services that use a custom TCP tunnel. */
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

    /** Tunnels of these services are made on the website, where the service is selected. */
    public boolean isSelectedOnWebsite() {
        return isHttps() || isTcp();
    }

    public boolean uses(String tunnelKind) {
        return tunnelKind.equals(isTcp() ? CUSTOM_TCP : tunnelType.getValue());
    }

    /** What a tunnel of the API is for services, custom tunnels have no type there. */
    static String tunnelKind(String tunnelType, PortType portType, int portCount) {
        if (tunnelType != null) {
            return tunnelType;
        }
        return portType == PortType.Tcp && portCount == 1 ? CUSTOM_TCP : "custom";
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
