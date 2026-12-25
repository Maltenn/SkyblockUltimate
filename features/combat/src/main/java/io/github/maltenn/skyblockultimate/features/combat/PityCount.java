package io.github.maltenn.skyblockultimate.features.combat;

final class PityCount {
    // Hypixel patch notes 0.27.2 (docs/game/guides/crimson-isle.md): after 750 kills the next one brings a Vanquisher.
    private static final long SURE = 750;

    private long kills;

    long kills() {
        return kills;
    }

    void kill() {
        if (kills < Long.MAX_VALUE) kills++;
    }

    void spawned() {
        kills = 0;
    }

    long multiplier() {
        return kills >= 640 ? 2 : 1;
    }

    /** Kills until the next one is certain. */
    long left() {
        return Math.max(0, SURE - kills);
    }

    String encode() {
        return Long.toString(kills);
    }

    void decode(String text) {
        try {
            kills = text != null && text.chars().allMatch(Character::isDigit) ? Long.parseLong(text) : 0;
        } catch (NumberFormatException ignored) {
            kills = 0;
        }
    }
}
