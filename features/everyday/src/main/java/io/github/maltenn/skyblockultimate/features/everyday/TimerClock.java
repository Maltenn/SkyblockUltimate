package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;

/** Wall time supplied by the caller. Paused time never enters the accumulated duration. */
final class TimerClock {
    enum Mode { STOPWATCH, COUNTDOWN }
    enum State { IDLE, RUNNING, PAUSED, DONE }
    enum Edge { WARNING, ZERO }

    private State state = State.IDLE;
    private Mode mode = Mode.STOPWATCH;
    private long nextLength, length, warning, accumulated, started, runs;
    private boolean warned, repeat;

    void configure(Mode mode, long lengthMillis, long warnMillis, boolean repeat) {
        nextLength = Math.max(1, lengthMillis);
        warning = warnMillis;
        this.repeat = repeat;
        if (this.mode != mode) reset();
        this.mode = mode;
        if (state == State.IDLE) length = nextLength;
    }

    State state() { return state; }
    Mode mode() { return mode; }
    long runs() { return runs; }
    long length() { return length; }

    void start(long now) {
        if (state == State.RUNNING) return;
        if (state != State.PAUSED) {
            reset();
            runs++;
        }
        started = now;
        state = State.RUNNING;
    }

    void restart(long now) {
        reset();
        start(now);
    }

    void pause(long now) {
        if (state != State.RUNNING) return;
        accumulated = elapsed(now);
        state = State.PAUSED;
    }

    OptionalLong finish(long now) {
        if (mode == Mode.COUNTDOWN) {
            reset();
            return OptionalLong.empty();
        }
        if (state != State.RUNNING && state != State.PAUSED) return OptionalLong.empty();
        pause(now);
        state = State.DONE;
        return accumulated > 0 ? OptionalLong.of(accumulated) : OptionalLong.empty();
    }

    void reset() {
        state = State.IDLE;
        accumulated = 0;
        warned = false;
        length = nextLength;
    }

    long elapsed(long now) {
        return accumulated + (state == State.RUNNING ? Math.max(0, now - started) : 0);
    }

    long left(long now) { return Math.max(0, length - elapsed(now)); }
    float progress(long now) { return length == 0 ? 0 : (float) left(now) / length; }

    List<Edge> advance(long now) {
        if (mode != Mode.COUNTDOWN || state != State.RUNNING) return List.of();
        long elapsed = elapsed(now);
        if (elapsed < length && (warned || warning <= 0 || length - elapsed > warning)) return List.of();
        List<Edge> edges = new ArrayList<>();
        int zeros = 0;
        while (true) {
            if (!warned && warning > 0 && length - elapsed <= warning) {
                edges.add(Edge.WARNING);
                warned = true;
            }
            if (elapsed < length) break;
            edges.add(Edge.ZERO);
            if (!repeat) {
                accumulated = length;
                state = State.DONE;
                break;
            }
            elapsed -= length;
            // Skip excess whole periods arithmetically, keeping both the phase and run count.
            if (++zeros == 10) {
                runs += elapsed / nextLength;
                elapsed %= nextLength;
            }
            restart(now - elapsed);
        }
        return edges;
    }
}
