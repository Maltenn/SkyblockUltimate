package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.Locale;

enum BlessingType {
    POWER, TIME, LIFE, STONE, WISDOM;

    String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    String label() {
        return name().charAt(0) + id().substring(1);
    }
}
