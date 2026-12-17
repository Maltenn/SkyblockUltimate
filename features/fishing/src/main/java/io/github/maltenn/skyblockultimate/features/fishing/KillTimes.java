package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.features.fishing.RareCreatures.Ended;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

final class KillTimes {
    private KillTimes() {}

    record Measured(long fightMillis, long aliveMillis, boolean oneHit, boolean clean) {}

    static Optional<Measured> measure(Ended e) {
        return e.firstHit().or(e::lastFull).map(start -> new Measured(elapsed(start, e.end()),
                elapsed(e.first(), e.end()), e.firstHit().isEmpty(), e.fresh() && e.reason().equals("killed")));
    }

    static long elapsed(Instant start, Instant end) {
        return Math.max(0, Duration.between(start, end).toMillis());
    }

    static long average(double millis, double count) {
        return count > 0 ? Math.round(millis / count) : -1;
    }

    static String format(long millis) {
        long seconds = Math.max(0, millis) / 1000;
        if (seconds >= 60) return seconds / 60 + (seconds % 60 < 10 ? ":0" : ":") + seconds % 60;
        if (seconds >= 10) return seconds + "s";
        long tenths = Math.max(0, millis) / 100;
        return tenths / 10 + "." + tenths % 10 + "s";
    }
}
