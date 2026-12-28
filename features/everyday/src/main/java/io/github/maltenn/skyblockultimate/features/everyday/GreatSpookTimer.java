package io.github.maltenn.skyblockultimate.features.everyday;

import java.time.Duration;
import java.time.Instant;
import java.util.OptionalLong;

/** SkyHanni TheGreatSpook.kt; single source, check in playtest. */
final class GreatSpookTimer {
    static final int BASE = 360;
    static final int REDUCTION = 3;
    /** No Fear stat makes the wait shorter than this (wiki, Primal Fear, read 2026-12-28). */
    static final int SHORTEST = 15;

    private long base = BASE;
    private long reduction = REDUCTION;
    private Instant spawn;
    private OptionalLong fear = OptionalLong.empty();
    private boolean armed;

    void configure(long seconds, long perFear) {
        base = seconds;
        reduction = perFear;
    }

    void spawned(Instant now) {
        spawn = now;
        armed = true;
    }

    void fear(OptionalLong value) {
        fear = value;
    }

    long secondsLeft(Instant now) {
        if (spawn == null) return -1;
        // A disappearing Stats widget cannot undo a completed cooldown.
        if (!armed) return 0;
        long cooldown = Math.max(SHORTEST, base - reduction * Math.min(base, fear.orElse(0)));
        return Math.max(0, cooldown - Math.max(0, Duration.between(spawn, now).getSeconds()));
    }

    void restore(Instant time, Instant now, boolean completed) {
        spawned(time);
        armed = !completed;
        baseline(now);
    }

    void baseline(Instant now) {
        if (secondsLeft(now) == 0) armed = false;
    }

    boolean readyOnce(Instant now) {
        if (!armed || secondsLeft(now) != 0) return false;
        armed = false;
        return true;
    }
}
