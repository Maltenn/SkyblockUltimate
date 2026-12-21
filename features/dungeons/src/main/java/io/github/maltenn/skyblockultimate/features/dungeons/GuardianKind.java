package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.Locale;

enum GuardianKind {
    HEALTHY("Healthy"), REINFORCED("Reinforced"), LASER("Laser"), CHAOS("Chaos");

    final String display;

    GuardianKind(String display) {
        this.display = display;
    }

    String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    static GuardianKind of(String word) {
        return valueOf(word.toUpperCase(Locale.ROOT));
    }
}
