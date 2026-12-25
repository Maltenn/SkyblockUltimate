package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.OptionalDouble;

final class BloodPhase {
    enum State { IDLE, OPEN, SPAWNING, SPAWNED, DONE, FAILED }

    private State state = State.IDLE;
    private boolean greeted;
    private long start, moved, end, summons;
    private long spawnMillis = -1;
    private double delay = -1;
    private boolean server;

    State state() { return state; }
    long start() { return start; }
    long moved() { return moved; }
    long end() { return end; }
    long summons() { return summons; }
    long spawnMillis() { return spawnMillis; }
    double delay() { return delay; }
    boolean server() { return server; }
    double lag() { return server ? (moved - start) / 1000.0 - delay : 0; }

    boolean raising() {
        return state == State.OPEN || state == State.SPAWNING;
    }

    boolean active() {
        return raising() || state == State.SPAWNED;
    }

    long elapsed(long now) {
        return state == State.IDLE ? 0 : Math.max(0, (active() ? now : end) - start);
    }

    void open(long now) {
        if (state != State.IDLE) return;
        start = now;
        state = State.OPEN;
    }

    /** Everything the Watcher does is timed from here, however long the door was open before somebody walked in. */
    void greeting(long now) {
        open(now);
        if (!greeted && state == State.OPEN && now >= start) {
            greeted = true;
            start = now;
        }
    }

    void summon(long now) {
        if (!raising() || now < start) return;
        state = State.SPAWNING;
        summons++;
    }

    boolean move(long now, OptionalDouble ticks) {
        if (!raising() || delay >= 0 || now < start) return false;
        moved = now;
        server = ticks.isPresent();
        delay = server ? ticks.getAsDouble() / 20 : elapsed(now) / 1000.0;
        state = State.SPAWNING;
        return true;
    }

    void spawned(long now) {
        if (!raising() || now < start) return;
        spawnMillis = elapsed(now);
        state = State.SPAWNED;
    }

    void done(long now) {
        if (!active() || now < start) return;
        state = State.DONE;
        end = now;
    }

    void failed(long now) {
        if (!active() || now < start) return;
        state = State.FAILED;
        end = now;
    }
}
