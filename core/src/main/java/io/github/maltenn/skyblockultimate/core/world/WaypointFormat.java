package io.github.maltenn.skyblockultimate.core.world;

import java.util.Locale;

/** Clipboard formats. Legacy versions are accepted by their current reader. */
public enum WaypointFormat {
    SBU, SKYBLOCKER, SKYTILS, COLEWEIGHT, TEXT;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public boolean exportable() {
        return true;
    }

    public static WaypointFormat fromId(String id) {
        for (var format : values()) {
            if (format.id().equalsIgnoreCase(id)) return format;
        }
        throw new IllegalArgumentException("Unknown format. Use sbu, skyblocker, skytils, coleweight or text");
    }
}
