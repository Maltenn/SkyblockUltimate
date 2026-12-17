package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.Optional;

enum DungeonClass {
    ARCHER("Archer", "archer", 0x55E0AF68),
    BERSERK("Berserk", "berserk", 0x55F7768E),
    HEALER("Healer", "healer", 0x5566D9A0),
    MAGE("Mage", "mage", 0x557AA2F7),
    TANK("Tank", "tank", 0x55A9B1D6);

    final String display;
    final String letter;
    final String id;
    final int tint;

    DungeonClass(String display, String id, int tint) {
        this.display = display;
        this.letter = display.substring(0, 1);
        this.id = id;
        this.tint = tint;
    }

    static Optional<DungeonClass> of(String word) {
        for (var cls : values()) {
            if (cls.id.equalsIgnoreCase(word)) return Optional.of(cls);
        }
        return Optional.empty();
    }
}
