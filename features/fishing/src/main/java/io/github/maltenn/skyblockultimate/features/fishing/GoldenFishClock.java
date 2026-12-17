package io.github.maltenn.skyblockultimate.features.fishing;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** All durations are seconds. A missing start is valid for a fish seen mid-session. */
final class GoldenFishClock {
    enum State { IDLE, WAITING, WINDOW, OVERDUE, SPAWNED, WEAK }

    record Limits(long earliest, long latest, long recast, long despawn) {
        Limits {
            earliest = Math.max(0, earliest);
            latest = Math.max(earliest, latest);
        }

        static Limits adjusted(long minMinutes, long maxMinutes, long level, long step, long recast, long despawn) {
            long saving = level * step;
            return new Limits(minMinutes * 60 - saving, maxMinutes * 60 - saving, recast, despawn);
        }
    }

    private Instant start;
    private Instant lastCast;
    private Instant lastContact;
    private boolean weak;
    private long hooks;
    private final List<Long> waits = new ArrayList<>();

    void cast(Instant now) {
        if (idle()) start = now;
        lastCast = now;
    }

    void spawned(Instant now) {
        if (up()) return;
        if (start != null) {
            waits.addFirst(elapsed(now));
            if (waits.size() > 5) waits.removeLast();
        }
        lastContact = now;
    }

    void hooked(Instant now) {
        lastContact = now;
        hooks++;
    }

    void weak(Instant now) {
        if (!up()) lastContact = now;
        weak = true;
    }

    void caught(Instant now) { restart(now); }
    void escaped(Instant now) { restart(now); }

    private void restart(Instant now) {
        reset();
        cast(now);
    }

    boolean expire(Instant now, Limits limits) {
        if (up() || idle() || castLeft(now, limits) > 0) return false;
        reset();
        return true;
    }

    // Clock resets within a profile preserve measured waits.
    void reset() {
        start = lastCast = lastContact = null;
        hooks = 0;
        weak = false;
    }

    boolean idle() { return start == null && !up(); }
    boolean up() { return lastContact != null; }
    long hooks() { return hooks; }
    List<Long> waits() { return List.copyOf(waits); }
    long lastWait() { return waits.isEmpty() ? -1 : waits.getFirst(); }
    int waitCount() { return waits.size(); }

    long averageWait() {
        if (waits.isEmpty()) return -1;
        long total = 0;
        for (long wait : waits) total += wait;
        return Math.round((double) total / waits.size());
    }

    State state(Instant now, Limits limits) {
        if (weak) return State.WEAK;
        if (up()) return State.SPAWNED;
        if (idle()) return State.IDLE;
        long seconds = elapsed(now);
        if (seconds < limits.earliest) return State.WAITING;
        return seconds <= limits.latest ? State.WINDOW : State.OVERDUE;
    }

    private static long since(Instant from, Instant now) {
        return from == null ? -1 : Math.max(0, Duration.between(from, now).getSeconds());
    }

    long elapsed(Instant now) { return since(start, now); }
    long earliestIn(Instant now, Limits limits) { return Math.max(0, limits.earliest - elapsed(now)); }
    long latestIn(Instant now, Limits limits) { return Math.max(0, limits.latest - elapsed(now)); }
    long castLeft(Instant now, Limits limits) { return Math.max(0, limits.recast - since(lastCast, now)); }
    long despawnIn(Instant now, Limits limits) { return Math.max(0, limits.despawn - since(lastContact, now)); }

    long windowShare(Instant now, Limits limits) {
        long seconds = elapsed(now);
        if (seconds >= limits.latest) return 100;
        if (seconds <= limits.earliest) return 0;
        return 100 * (seconds - limits.earliest) / (limits.latest - limits.earliest);
    }
}
