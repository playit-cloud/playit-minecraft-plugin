package gg.playit.services;

import de.maxhenkel.voicechat.api.BukkitVoicechatService;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatSocket;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.VoiceHostEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStartingEvent;
import gg.playit.tunnel.UdpEndpoint;
import org.bukkit.Server;

import java.net.InetSocketAddress;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.logging.Logger;

/** Tells voice chat clients to connect to the tunnel. Must only be loaded when Simple Voice Chat is installed. */
public class VoiceChatHook implements VoicechatPlugin {
    private static final Logger log = Logger.getLogger(VoiceChatHook.class.getName());
    private static volatile VoiceChatSocket current;

    /** Follows voice chat, which opens its socket late and opens another one when its port changes. */
    private static final UdpEndpoint ENDPOINT = new UdpEndpoint() {
        @Override
        public boolean isRunning() {
            var socket = current;
            return socket != null && socket.isRunning();
        }

        @Override
        public boolean receive(InetSocketAddress player, byte[] data, Consumer<byte[]> reply) {
            var socket = current;
            return socket != null && socket.receive(player, data, reply);
        }
    };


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

    /** Where tunnel traffic enters voice chat. */
    static UdpEndpoint endpoint() {
        return ENDPOINT;
    }

    @Override
    public String getPluginId() {
        return "playit-gg";
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        registration.registerEvent(VoicechatServerStartingEvent.class, event -> {
            current = null;
            try {
                var original = event.getSocketImplementation();
                var socket = new VoiceChatSocket(original != null ? original : defaultSocket(event));
                event.setSocketImplementation(socket);
                current = socket;
            } catch (ReflectiveOperationException | LinkageError e) {
                log.warning("voice chat will see players on the tunnel with a local address: " + e);
            }
        });
        registration.registerEvent(VoiceHostEvent.class, event -> {
            var host = address.get();
            if (host != null) {
                event.setVoiceHost(host);
            }
        });
    }

    /** What voice chat creates itself when no plugin sets a socket, it is not part of its API. */
    private static VoicechatSocket defaultSocket(VoicechatServerStartingEvent event) throws ReflectiveOperationException {
        var type = Class.forName("de.maxhenkel.voicechat.plugins.impl.VoicechatSocketImpl", true, event.getClass().getClassLoader());
        return (VoicechatSocket) type.getDeclaredConstructor().newInstance();
    }
}
