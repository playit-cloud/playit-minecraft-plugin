package gg.playit.services;

import gg.playit.tunnel.ProxyProtocol;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.plugin.Plugin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Lets VotifierPlus take the addresses of voting sites from PROXY protocol headers, which it only does for listed peers. */
final class VotifierPlusConfig {
    private static final String TRUSTED = "TrustedProxyIps";

    private VotifierPlusConfig() {}

    /**
     * Whether the settings VotifierPlus has loaded trust our address. It refuses headers from anyone else, so the
     * file does not count before it was loaded. Versions without the setting are not sent headers.
     */
    static boolean isTrusted(Plugin plugin) {
        try {
            var config = plugin.getClass().getField("configFile").get(plugin);
            var data = (ConfigurationSection) config.getClass().getMethod("getData").invoke(config);
            return data.getStringList(TRUSTED).contains(ProxyProtocol.SOURCE);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    /** Adds our address to the file. Returns true when that changed it. */
    static boolean addTrust(Path file) throws IOException {
        var lines = new ConfigLines(Files.readString(file));
        if (!addTrust(lines)) {
            return false;
        }

        var backup = file.resolveSibling("config.yml.before-playit");
        if (!Files.exists(backup)) {
            Files.copy(file, backup);
        }
        var temp = file.resolveSibling("config.yml.playit-tmp");
        Files.writeString(temp, lines.toString());
        Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        return true;
    }

    /** A list that an admin already filled in as a block is left alone. */
    static boolean addTrust(ConfigLines lines) {
        var current = lines.get(TRUSTED);
        if (current == null || !current.startsWith("[") || !current.endsWith("]") || current.contains(ProxyProtocol.SOURCE)) {
            return false;
        }
        var entries = current.substring(1, current.length() - 1).trim();
        return lines.set("[" + (entries.isEmpty() ? "" : entries + ", ") + "\"" + ProxyProtocol.SOURCE + "\"]", TRUSTED);
    }
}
