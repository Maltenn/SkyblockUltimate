package io.github.maltenn.skyblockultimate.features.mining;

import java.util.Locale;
import java.util.Optional;

enum CorpseType {
    LAPIS("Lapis", null),
    UMBER("Umber", "UMBER_KEY"),
    TUNGSTEN("Tungsten", "TUNGSTEN_KEY"),
    VANGUARD("Vanguard", "SKELETON_KEY"),
    UNKNOWN("Unknown", null);

    private final String label;
    private final String key;

    CorpseType(String label, String key) {
        this.label = label;
        this.key = key;
    }

    String label() { return label; }
    String id() { return name().toLowerCase(Locale.ROOT); }
    Optional<String> key() { return Optional.ofNullable(key); }

    static Optional<CorpseType> of(String word) {
        for (CorpseType type : values()) {
            if (type != UNKNOWN && type.label.equalsIgnoreCase(word)) return Optional.of(type);
        }
        return Optional.empty();
    }
}
