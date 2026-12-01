package gg.playit.services;

import io.netty.channel.Channel;
import org.bukkit.Server;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.regex.Pattern;

/** Finds supported plugins on this server and where they listen. */
public class ServiceDetector {
    private static final Pattern BLUEMAP_ENABLED = Pattern.compile("(?m)^\\s*\"?enabled\"?\\s*[:=]\\s*\"?(\\w+)");
    private static final Pattern BLUEMAP_PORT = Pattern.compile("(?m)^\\s*\"?port\"?\\s*[:=]\\s*\"?(\\d+)");
    private static final Pattern BLUEMAP_IP = Pattern.compile("(?m)^\\s*\"?ip\"?\\s*[:=]\\s*\"?([0-9A-Fa-f.:]+)");

    private final Server server;

    public ServiceDetector(Server server) {
        this.server = server;
    }

    /** The result of looking for one service. A service without an address cannot have a tunnel, for the given reason. */
    public record Detected(InetSocketAddress address, String problem, boolean trustsLoopback, boolean proxyProtocol) {
        static Detected at(String host, int port) throws IOException {
            if (port < 1 || 65535 < port) {
                return problem("invalid port " + port);
            }
            var ip = host == null || host.isBlank() || host.equals("*") ? null : InetAddress.getByName(host.trim());
            if (ip == null || ip.isAnyLocalAddress()) {
                ip = InetAddress.getByName("127.0.0.1");
            }
            return new Detected(new InetSocketAddress(ip, port), null, false, false);
        }

        static Detected problem(String problem) {
            return new Detected(null, problem, false, false);
        }
    }

    public boolean isInstalled(Service service) {
        var plugin = plugin(service);
        return plugin != null && plugin.isEnabled();
    }

    /** Returns null when the plugin is not installed or not enabled. */
    public Detected detect(Service service) {
        if (!isInstalled(service)) {
            return null;
        }

        try {
            return switch (service) {
                case SIMPLE_VOICE_CHAT -> detectVoiceChat();
                case GEYSER -> detectGeyser();
                case DYNMAP -> detectDynmap();
                case BLUEMAP -> detectBlueMap();
                case VOTIFIER -> detectInConfig(service, "host", "port");
                case VOTIFIER_PLUS -> {
                    var detected = detectInConfig(service, "host", "port");
                    yield new Detected(detected.address, detected.problem, false, VotifierPlusConfig.isTrusted(plugin(service)));
                }
                case VOTE_SPEED -> detectVoteSpeed();
                case JEX_VOTE -> detectInConfig(service, "votifier.host", "votifier.port");
            };
        } catch (Exception e) {
            return Detected.problem("could not read its configuration: " + e);
        }
    }

    public Path dataFolder(Service service) {
        return plugin(service).getDataFolder().toPath();
    }

    private Plugin plugin(Service service) {
        var plugin = server.getPluginManager().getPlugin(service.pluginName);
        /* the lookup also finds plugins that declare to provide another one, like VotifierPlus does for Votifier */
        return plugin != null && plugin.getName().equals(service.pluginName) ? plugin : null;
    }

    private Detected detectInConfig(Service service, String host, String port) throws IOException {
        var config = YamlConfiguration.loadConfiguration(dataFolder(service).resolve("config.yml").toFile());
        if (!config.contains(port)) {
            return Detected.problem("its config.yml has no " + port);
        }
        if (config.getInt(port) < 1) {
            return Detected.problem("its vote listener is turned off");
        }
        return Detected.at(config.getString(host), config.getInt(port));
    }

    /** Uses the port it really listens on, VoteSpeed picks another one when the configured port is taken. */
    private Detected detectVoteSpeed() throws IOException {
        var detected = detectInConfig(Service.VOTE_SPEED, "receiver.host", "receiver.port");
        if (detected.address == null) {
            return detected;
        }
        try {
            var manager = privateField(plugin(Service.VOTE_SPEED), "receiverManager");
            if (privateField(manager, "serverChannel") instanceof Channel channel && channel.localAddress() instanceof InetSocketAddress bound) {
                return Detected.at(bound.getAddress().getHostAddress(), bound.getPort());
            }
        } catch (ReflectiveOperationException | RuntimeException ignore) {
            /* the configured port is the best guess */
        }
        return detected;
    }

    private static Object privateField(Object owner, String name) throws ReflectiveOperationException {
        var field = owner.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(owner);
    }

    private Detected detectVoiceChat() throws IOException {
        var properties = new Properties();
        try (var in = Files.newInputStream(dataFolder(Service.SIMPLE_VOICE_CHAT).resolve("voicechat-server.properties"))) {
            properties.load(in);
        }

        if (!properties.getProperty("voice_host", "").isBlank()) {
            return Detected.problem("voice_host is set in voicechat-server.properties, clear it to use a playit tunnel");
        }

        int port = Integer.parseInt(properties.getProperty("port", "24454").trim());
        /* the voice chat default is to bind to the same address as the Minecraft server */
        var bind = properties.getProperty("bind_address", "").trim();
        return Detected.at(bind.isEmpty() ? server.getIp() : bind, port == -1 ? server.getPort() : port);
    }

    private Detected detectGeyser() throws IOException {
        var config = new GeyserConfig(dataFolder(Service.GEYSER).resolve("config.yml"));
        if (!config.supportsNetherNet()) {
            return Detected.problem("this version of Geyser does not support NetherNet, update Geyser");
        }
        if (config.usesOtherSignaling()) {
            return Detected.problem("Geyser is already registered with another NetherNet signaling service");
        }
        return Detected.at(config.address(), config.netherNetPort());
    }

    private Detected detectDynmap() throws IOException {
        var file = dataFolder(Service.DYNMAP).resolve("configuration.txt");
        var config = YamlConfiguration.loadConfiguration(file.toFile());
        if (config.getBoolean("disable-webserver", false)) {
            return Detected.problem("its web server is disabled");
        }
        var detected = Detected.at(config.getString("webserver-bindaddress"), config.getInt("webserver-port", 8123));
        return new Detected(detected.address, detected.problem, config.getStringList("trusted-proxies").contains("127.0.0.1"), false);
    }

    private Detected detectBlueMap() throws IOException {
        var config = Files.readString(dataFolder(Service.BLUEMAP).resolve("webserver.conf"));
        var enabled = BLUEMAP_ENABLED.matcher(config);
        if (enabled.find() && enabled.group(1).equals("false")) {
            return Detected.problem("its web server is disabled");
        }
        var port = BLUEMAP_PORT.matcher(config);
        var ip = BLUEMAP_IP.matcher(config);
        return Detected.at(ip.find() ? ip.group(1) : null, port.find() ? Integer.parseInt(port.group(1)) : 8100);
    }
}
