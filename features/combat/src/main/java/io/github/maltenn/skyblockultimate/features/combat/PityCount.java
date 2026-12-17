package io.github.maltenn.skyblockultimate.features.combat;

final class PityCount {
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
        if (kills >= 1280) return 4;
        if (kills >= 960) return 3;
        return kills >= 640 ? 2 : 1;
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
