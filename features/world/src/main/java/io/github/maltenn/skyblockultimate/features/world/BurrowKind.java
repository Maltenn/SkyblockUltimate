package io.github.maltenn.skyblockultimate.features.world;

import java.util.Locale;

enum BurrowKind {
    START("Start", 0xFF9ECE6A), MOB("Mob", 0xFFF7768E),
    TREASURE("Treasure", 0xFFE0AF68), UNKNOWN("Burrow", 0xFFC0CAF5), GUESS("Guess", 0xFFB18CFF);

    final String word;
    final String value;
    final int colour;

    BurrowKind(String word, int colour) {
        this.word = word;
        this.colour = colour;
        value = name().toLowerCase(Locale.ROOT);
    }
}
