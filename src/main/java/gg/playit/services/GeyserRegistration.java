package gg.playit.services;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/**
 * Geyser saves its registration with the NetherNet signaling service and recovers it on every start, without sending
 * the token from config.yml again. After the tunnel is replaced, Geyser keeps registering as the old tunnel until that
 * saved registration is gone.
 */
public final class GeyserRegistration {
    private static final Logger log = Logger.getLogger(GeyserRegistration.class.getName());
    private static final Pattern TOKEN = Pattern.compile("pnx1\\.(\\d+)\\..+");
    private static final Pattern SERVICE = Pattern.compile("tun_(\\d+)");

    private GeyserRegistration() {}

    /** The internal id of the tunnel a token registers as, or -1 when it is not a playit token. */
    static long tokenTunnel(String token) {
        var match = token == null ? null : TOKEN.matcher(token);
        return match != null && match.matches() ? Long.parseLong(match.group(1)) : -1;
    }

    /** The internal id of the tunnel Geyser's saved registration belongs to, or -1 when there is none. */
    static long registeredTunnel(Path geyserFolder) {
        var file = stateDirectory(geyserFolder).resolve("provider-state.json");
        if (!Files.isRegularFile(file)) {
            return -1;
        }
        try {
            var service = new ObjectMapper().readTree(file.toFile()).path("registration").path("serviceId").asText();
            var match = SERVICE.matcher(service);
            return match.matches() ? Long.parseLong(match.group(1)) : -1;
        } catch (IOException | RuntimeException e) {
            log.fine("cannot read Geyser's NetherNet registration: " + e);
            return -1;
        }
    }

    /** True when Geyser has a saved registration for another tunnel than the token. */
    static boolean isStale(Path geyserFolder, String token) {
        long registered = registeredTunnel(geyserFolder);
        long configured = tokenTunnel(token);
        return registered != -1 && configured != -1 && registered != configured;
    }

    /**
     * Moves Geyser's saved registration aside when it belongs to another tunnel than the token in its config.yml, so
     * Geyser registers again with the token. Only works before Geyser's NetherNet starts, which is after every plugin
     * is enabled. Geyser holds a lock on the state while NetherNet runs, then nothing is changed.
     */
    public static void forgetStale(Path geyserFolder) {
        try {
            var config = new GeyserConfig(geyserFolder.resolve("config.yml"));
            if (!config.supportsNetherNet() || config.usesOtherSignaling() || !isStale(geyserFolder, config.token())) {
                return;
            }

            var directory = stateDirectory(geyserFolder);
            try (var lockChannel = FileChannel.open(directory.resolve("provider.lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE)) {
                var lock = lockChannel.tryLock();
                if (lock == null) {
                    return;
                }
                try {
                    var state = directory.resolve("provider-state.json");
                    Files.move(state, directory.resolve("provider-state.json.before-playit"), StandardCopyOption.REPLACE_EXISTING);
                    log.info("Geyser was registered as a previous NetherNet tunnel, it registers again with the new tunnel");
                } finally {
                    lock.release();
                }
            } catch (OverlappingFileLockException e) {
                /* Geyser's NetherNet is running */
            }
        } catch (IOException | RuntimeException e) {
            log.warning("could not reset Geyser's NetherNet registration: " + e);
        }
    }

    private static Path stateDirectory(Path geyserFolder) {
        return geyserFolder.resolve("nethernet").resolve("provider-state");
    }
}
