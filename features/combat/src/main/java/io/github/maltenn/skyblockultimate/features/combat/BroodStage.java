package io.github.maltenn.skyblockultimate.features.combat;

import java.util.Locale;
import java.util.Optional;

enum BroodStage {
    SLAIN, DORMANT, SOON, AWAKENING, IMMINENT, ALIVE;

    static Optional<BroodStage> of(String word) {
        String plain = word.endsWith("!") ? word.substring(0, word.length() - 1) : word;
        for (var stage : values()) if (stage.name().equalsIgnoreCase(plain)) return Optional.of(stage);
        return Optional.empty();
    }

    BroodStage next() { return this == ALIVE ? SLAIN : values()[ordinal() + 1]; }
    String id() { return name().toLowerCase(Locale.ROOT); }
    String label() { return name().charAt(0) + id().substring(1); }
}
