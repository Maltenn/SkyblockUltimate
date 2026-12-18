package io.github.maltenn.skyblockultimate.features.everyday;

enum ServerAge {
    UNKNOWN, SAME, RESTARTED;

    record Reading(long ticks, long millis) {}

    static ServerAge compare(Reading before, Reading after) {
        if (before == null || after == null) return UNKNOWN;
        long elapsed = Math.max(0, after.millis - before.millis);
        long delta = after.ticks - before.ticks;
        return delta < 0 || delta > elapsed * 0.0204 + 200 ? RESTARTED : SAME;
    }
}
