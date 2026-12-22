package io.github.maltenn.skyblockultimate.features.world;

final class TimeText {
    private TimeText() {}

    static String duration(long millis) {
        long tenths = Math.round(millis / 100.0);
        if (tenths < 600) return tenths / 10 + "." + tenths % 10 + "s";
        long seconds = Math.round(millis / 1000.0);
        return clock(seconds);
    }

    static String clock(long seconds) {
        return seconds < 3600 ? seconds / 60 + ":" + padded(seconds % 60)
                : seconds / 3600 + ":" + padded(seconds / 60 % 60) + ":" + padded(seconds % 60);
    }

    static String padded(long value) {
        return value >= 0 && value < 10 ? "0" + value : Long.toString(value);
    }

    static String faster(long delta) { return "faster by " + duration(delta); }

    static String time(long millis, boolean full, boolean oneHit) {
        if (oneHit) return "under " + duration(Math.max(100, Math.ceilDiv(millis, 100) * 100));
        return (full ? "" : "~") + duration(millis);
    }

    static String name(RareKind kind) {
        return kind == RareKind.INQUISITOR ? "Inquisitor" : kind.word;
    }
}
