package gg.playit.services;

import de.maxhenkel.voicechat.api.BukkitVoicechatService;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.VoiceHostEvent;
import org.bukkit.Server;

import java.util.function.Supplier;

/** Tells voice chat clients to connect to the tunnel. Must only be loaded when Simple Voice Chat is installed. */
public class VoiceChatHook implements VoicechatPlugin {
    private final Supplier<String> address;

    private VoiceChatHook(Supplier<String> address) {
        this.address = address;
    }

    public static boolean register(Server server, Supplier<String> address) {
        var service = server.getServicesManager().load(BukkitVoicechatService.class);
        if (service == null) {
            return false;
        }
        service.registerPlugin(new VoiceChatHook(address));
        return true;
    }

    @Override
    public String getPluginId() {
        return "playit-gg";
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(VoiceHostEvent.class, event -> {
            var host = address.get();
            if (host != null) {
                event.setVoiceHost(host);
            }
        });
    }
}
