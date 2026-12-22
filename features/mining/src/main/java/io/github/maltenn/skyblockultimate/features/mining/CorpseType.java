package io.github.maltenn.skyblockultimate.features.mining;

import java.util.Locale;
import java.util.Optional;

enum CorpseType {
    LAPIS("Lapis", null, "LAPIS_ARMOR_HELMET"),
    UMBER("Umber", "UMBER_KEY", "ARMOR_OF_YOG_HELMET"),
    TUNGSTEN("Tungsten", "TUNGSTEN_KEY", "MINERAL_HELMET"),
    VANGUARD("Vanguard", "SKELETON_KEY", "VANGUARD_HELMET"),
    UNKNOWN("Unknown", null, null);

    private final String label;
    private final String key;
    private final String helmet;

    CorpseType(String label, String key, String helmet) {
        this.helmet = helmet;
        this.label = label;
        this.key = key;
    }

    String label() { return label; }
    String id() { return name().toLowerCase(Locale.ROOT); }
    Optional<String> key() { return Optional.ofNullable(key); }

    String helmet() { return helmet; }

    static Optional<CorpseType> ofHelmet(String skyblockId) {
        for (CorpseType type : values()) {
            if (type.helmet != null && type.helmet.equals(skyblockId)) return Optional.of(type);
        }
        return Optional.empty();
    }

    static Optional<CorpseType> of(String word) {
        for (CorpseType type : values()) {
            if (type != UNKNOWN && type.label.equalsIgnoreCase(word)) return Optional.of(type);
        }
        return Optional.empty();
    }
}
