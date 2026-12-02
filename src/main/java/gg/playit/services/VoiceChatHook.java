package gg.playit.services;

import de.maxhenkel.voicechat.api.BukkitVoicechatService;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatSocket;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.VoiceHostEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStartingEvent;
import gg.playit.tunnel.UdpEndpoint;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.net.InetSocketAddress;
import java.util.UUID;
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


    private final Plugin plugin;
    private final Supplier<String> address;
    /** The host players were told last, empty for the one from voice chat's own settings. Null before anyone asked. */
    private volatile String announced;

    private VoiceChatHook(Plugin plugin, Supplier<String> address) {
        this.plugin = plugin;
        this.address = address;
    }

    /** Returns what has to be told about every new address, or null when voice chat is not running. */
    public static Consumer<String> register(Plugin plugin, Supplier<String> address) {
        var service = plugin.getServer().getServicesManager().load(BukkitVoicechatService.class);
        if (service == null) {
            return null;
        }
        var hook = new VoiceChatHook(plugin, address);
        service.registerPlugin(hook);
        return hook::reconnectPlayers;
    }

    /** Players keep trying the host they were told, so those with another one have to be told the new one. */
    private void reconnectPlayers(String newAddress) {
        var host = newAddress == null ? "" : newAddress;
        if (announced == null || announced.equals(host) || !plugin.isEnabled()) {
            return;
        }
        announced = host;

        plugin.getServer().getScheduler().runTask(plugin, () -> {
            try {
                /* not part of the API, it is what voice chat does itself for players that timed out */
                var voicechat = Class.forName("de.maxhenkel.voicechat.Voicechat", true, BukkitVoicechatService.class.getClassLoader());
                var server = voicechat.getField("SERVER").get(null);
                var isCompatible = server.getClass().getMethod("isCompatible", Player.class);
                var connect = server.getClass().getMethod("initializePlayerConnection", Player.class);
                var voiceServer = server.getClass().getMethod("getServer").invoke(server);
                if (voiceServer == null) {
                    return;
                }
                /* a player that still has a connection would ignore the new address */
                var disconnect = voiceServer.getClass().getMethod("disconnectClient", UUID.class);
                for (var player : plugin.getServer().getOnlinePlayers()) {
                    if (Boolean.TRUE.equals(isCompatible.invoke(server, player))) {
                        disconnect.invoke(voiceServer, player.getUniqueId());
                        connect.invoke(server, player);
                        log.info("voice chat of " + player.getName() + " moves to " + (host.isEmpty() ? "the server's own address" : host));
                    }
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
                log.warning("players have to rejoin to use the new voice chat address: " + e);
            }
        });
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
            announced = host == null ? "" : host;
        });
    }

    /** What voice chat creates itself when no plugin sets a socket, it is not part of its API. */
    private static VoicechatSocket defaultSocket(VoicechatServerStartingEvent event) throws ReflectiveOperationException {
        var type = Class.forName("de.maxhenkel.voicechat.plugins.impl.VoicechatSocketImpl", true, event.getClass().getClassLoader());
        return (VoicechatSocket) type.getDeclaredConstructor().newInstance();
    }
}
