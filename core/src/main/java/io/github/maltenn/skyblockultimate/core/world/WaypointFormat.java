package io.github.maltenn.skyblockultimate.core.world;

import java.util.Locale;

/** Clipboard formats. Legacy versions are accepted by their current reader. */
public enum WaypointFormat {
    SBU("SBU", "Keeps names, colours and islands"),
    SKYBLOCKER("Skyblocker", "Keeps names, colours and islands"),
    SKYTILS("Skytils", "Keeps names, colours and islands"),
    COLEWEIGHT("Coleweight", "One numbered route. Keeps colours, not names"),
    TEXT("Text", "Places as plain lines, for anyone to read");

    private final String label, keeps;

    WaypointFormat(String label, String keeps) {
        this.label = label;
        this.keeps = keeps;
    }

    /** Its name for the player. */
    public String label() {
        return label;
    }

    /** What of a waypoint it can carry, in one line. */
    public String keeps() {
        return keeps;
    }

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
