package io.github.maltenn.skyblockultimate.features.dungeons;

/** Account-wide wall time, including time spent transferring between servers. */
final class NextRunClock {
    private long start, end;

    void start(long now, long seconds) {
        start = now;
        end = now + seconds * 1000;
    }

    long remaining(long now) {
        return Math.max(0, end - now + 999) / 1000;
    }

    boolean moved(long now) {
        return now - start >= 5000;
    }
}
