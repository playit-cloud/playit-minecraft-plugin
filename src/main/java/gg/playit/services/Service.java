package gg.playit.services;

import gg.playit.api.model.enums.TunnelType;

/** Another plugin on this server that can have its own tunnel. */
public enum Service {
    SIMPLE_VOICE_CHAT("simple-voice-chat", "voicechat", "Simple Voice Chat", TunnelType.McSimpleVoiceChat),
    GEYSER("geyser", "Geyser-Spigot", "Geyser", TunnelType.NetherNet),
    DYNMAP("dynmap", "dynmap", "Dynmap", TunnelType.Https),
    BLUEMAP("bluemap", "BlueMap", "BlueMap", TunnelType.Https);

    /** Name in config.yml and commands. */
    public final String id;
    public final String pluginName;
    /** Name shown to users, also the name of the tunnel. */
    public final String label;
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

    public static Service fromId(String id) {
        for (var service : values()) {
            if (service.id.equals(id)) {
                return service;
            }
        }
        return null;
    }
}
