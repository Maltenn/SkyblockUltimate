package io.github.maltenn.skyblockultimate.features.items;

final class CooldownText {
    private CooldownText() {}

    static String left(long millis) {
        long seconds = Math.ceilDiv(millis, 1000L);
        if (seconds < 60) return seconds + "s";
        long minutes = Math.ceilDiv(seconds, 60L);
        if (minutes < 60) return minutes + "m";
        return Math.min(999, Math.ceilDiv(minutes, 60L)) + "h";
    }
}
