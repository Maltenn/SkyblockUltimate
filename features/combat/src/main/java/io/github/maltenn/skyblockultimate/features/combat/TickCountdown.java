package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.skyblock.ServerHeartbeat;

/**
 * Time left of something the server counts in its own ticks. Follows the server's heartbeats, so lag makes it wait
 * as the game does. Without usable heartbeats the clock counts.
 */
final class TickCountdown {
    /** Further apart than this, and the heartbeats are not ticks. */
    private static final long TRUST = 60;
    private long length, startedAt, first = -1, latest = -1;
    private boolean running;

    void start(long ticks, long nowMillis) {
        length = ticks;
        startedAt = nowMillis;
        first = latest;
        running = true;
    }

    void stop() {
        running = false;
    }

    boolean running() {
        return running;
    }

    void accept(ServerHeartbeat beat) {
        // The first one after a start is where counting begins, and a smaller count is another server.
        if (first < 0 || beat.count() < latest) first = beat.count();
        latest = beat.count();
    }

    /** Ticks left, never below 0. */
    long left(long nowMillis) {
        long clock = Math.max(0, nowMillis - startedAt) / 50;
        long beats = first < 0 ? 0 : latest - first;
        long passed = beats == 0 || Math.abs(beats - clock) > TRUST ? clock : beats;
        return Math.max(0, length - passed);
    }
}
