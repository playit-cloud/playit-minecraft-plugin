package gg.playit.services;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Connects Geyser to a playit NetherNet tunnel through its config.yml. */
public class GeyserConfig {
    public static final String ENDPOINT = "https://nethernet.playit.gg";
    private static final String[] TRANSPORT = {"bedrock", "transport"};
    private static final String[] ADDRESS = {"bedrock", "address"};
    private static final String[] PORT = {"bedrock", "port"};
    private static final String[] WEBRTC_PORT = {"bedrock", "webrtc-port"};
    private static final String[] SIGNALING_MODE = {"bedrock", "signaling", "mode"};
    private static final String[] NXS_TOKEN = {"bedrock", "signaling", "nxs", "token"};
    private static final String[] NXS_ENDPOINT = {"bedrock", "signaling", "nxs", "endpoint"};

    private final Path file;
    private final ConfigLines lines;

    public GeyserConfig(Path file) throws IOException {
        this.file = file;
        this.lines = new ConfigLines(Files.readString(file));
    }

    GeyserConfig(String content) {
        this.file = null;
        this.lines = new ConfigLines(content);
    }

    public boolean supportsNetherNet() {
        return lines.get(TRANSPORT) != null && lines.get(WEBRTC_PORT) != null
                && lines.get(SIGNALING_MODE) != null && lines.get(NXS_TOKEN) != null && lines.get(NXS_ENDPOINT) != null;
    }

    public String token() {
        return lines.get(NXS_TOKEN);
    }

    public String address() {
        return lines.get(ADDRESS);
    }

    /** The UDP port NetherNet uses, or will use once configured. */
    public int netherNetPort() {
        int port = number(PORT, 19132);
        int webrtcPort = number(WEBRTC_PORT, 0);
        if (webrtcPort != 0) {
            return webrtcPort;
        }
        /* RakNet keeps the main port, NetherNet cannot share it */
        return usesRakNet() ? port + 1 : port;
    }

    /** True when the admin registered Geyser with their own signaling service account. */
    public boolean usesOtherSignaling() {
        return !lines.get(NXS_TOKEN).isEmpty() && !lines.get(NXS_ENDPOINT).startsWith(ENDPOINT);
    }

    public boolean isConfiguredFor(String token) {
        return !lines.get(TRANSPORT).equals("raknet")
                && !lines.get(SIGNALING_MODE).equals("builtin")
                && lines.get(NXS_TOKEN).equals(token)
                && lines.get(NXS_ENDPOINT).startsWith(ENDPOINT)
                && (!usesRakNet() || number(WEBRTC_PORT, 0) != 0);
    }

    /** Adds NetherNet next to whatever connection methods are already on, so current players keep their way to join. */
    public void configure(String token) {
        var transport = lines.get(TRANSPORT);
        int webrtcPort = netherNetPort();

        if (usesRakNet()) {
            lines.set(String.valueOf(webrtcPort), WEBRTC_PORT);
        }
        if (lines.get(SIGNALING_MODE).equals("builtin")) {
            /* builtin signaling serves direct joins, with RakNet too */
            lines.set("hybrid", SIGNALING_MODE);
        }
        if (transport.equals("raknet")) {
            lines.set("both", TRANSPORT);
        }
        lines.set("'" + token + "'", NXS_TOKEN);
        lines.set(ENDPOINT, NXS_ENDPOINT);
    }

    public void save() throws IOException {
        var backup = file.resolveSibling("config.yml.before-playit");
        if (!Files.exists(backup)) {
            Files.copy(file, backup);
        }
        /* Geyser may be reading the file right now */
        var temp = file.resolveSibling("config.yml.playit-tmp");
        Files.writeString(temp, lines.toString());
        Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
    }

    private boolean usesRakNet() {
        var transport = lines.get(TRANSPORT);
        return "raknet".equals(transport) || "both".equals(transport);
    }

    private int number(String[] path, int fallback) {
        try {
            return Integer.parseInt(lines.get(path));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    @Override
    public String toString() {
        return lines.toString();
    }
}
