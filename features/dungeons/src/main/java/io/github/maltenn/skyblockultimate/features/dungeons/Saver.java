package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.*;

enum Saver {
    BONZO("Bonzo", "Bonzo's Mask", 360, 3, "BONZO_MASK", "STARRED_BONZO_MASK"),
    SPIRIT("Spirit", "Spirit Mask", 30, 3, "SPIRIT_MASK", "STARRED_SPIRIT_MASK"),
    /** Odin InvincibilityTimer.kt: 80 ticks, a second longer than the masks. */
    PHOENIX("Phoenix", "Phoenix", 60, 4);

    private static final Map<String, Saver> ITEMS = new HashMap<>();
    static {
        for (Saver saver : values()) {
            for (String id : saver.ids) ITEMS.put(id, saver);
        }
    }

    final String label, display, key;
    final int cooldown, window;
    private final String[] ids;

    Saver(String label, String display, int cooldown, int window, String... ids) {
        this.label = label;
        this.display = display;
        this.cooldown = cooldown;
        this.window = window;
        this.ids = ids;
        key = name().toLowerCase(Locale.ROOT);
    }

    static Optional<Saver> ofItem(String id) {
        return Optional.ofNullable(ITEMS.get(id));
    }
}
