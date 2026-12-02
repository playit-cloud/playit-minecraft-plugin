package gg.playit.services;

import java.util.ArrayList;
import java.util.List;

/**
 * Reads and replaces single values of another plugin's YAML file while leaving every other line, including
 * comments, as it is. Only understands block mappings, which is how Geyser writes its config.
 */
public class ConfigLines {
    private final List<String> lines;

    public ConfigLines(String content) {
        this.lines = new ArrayList<>(List.of(content.split("\n", -1)));
    }

    /** The unquoted value at the path, or null when the path does not exist. */
    public String get(String... path) {
        int index = find(path);
        if (index < 0) {
            return null;
        }

        var line = lines.get(index);
        var value = line.substring(line.indexOf(':') + 1).trim();
        if (value.startsWith("'") || value.startsWith("\"")) {
            int end = value.indexOf(value.charAt(0), 1);
            return end < 0 ? value : value.substring(1, end);
        }
        int comment = value.startsWith("#") ? 0 : value.indexOf(" #");
        return comment < 0 ? value : value.substring(0, comment).trim();
    }

    /** Replaces a value. Returns false when the path does not exist. */
    public boolean set(String value, String... path) {
        int index = find(path);
        if (index < 0) {
            return false;
        }

        var line = lines.get(index);
        var lineEnd = line.endsWith("\r") ? "\r" : "";
        lines.set(index, line.substring(0, line.indexOf(':') + 1) + " " + value + lineEnd);
        return true;
    }

    private int find(String... path) {
        int depth = 0;
        int parentIndent = -1;
        int childIndent = -1;

        for (int i = 0; i < lines.size(); i++) {
            var line = lines.get(i);
            var text = line.trim();
            if (text.isEmpty() || text.startsWith("#") || text.startsWith("-")) {
                continue;
            }

            int indent = line.length() - line.stripLeading().length();
            if (indent <= parentIndent) {
                return -1;
            }
            if (childIndent < 0) {
                childIndent = indent;
            }
            if (indent != childIndent || !text.startsWith(path[depth] + ":")) {
                continue;
            }

            if (++depth == path.length) {
                return i;
            }
            parentIndent = indent;
            childIndent = -1;
        }

        return -1;
    }

    @Override
    public String toString() {
        return String.join("\n", lines);
    }
}
