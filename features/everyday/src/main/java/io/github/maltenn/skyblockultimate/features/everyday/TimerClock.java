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
    private boolean warned, repeat, playerStarted;
    /** The elapsed time at the end of each lap. */
    private final List<Long> laps = new ArrayList<>();
    static final int MOST_LAPS = 99;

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
    boolean playerStarted() { return playerStarted; }

    /** A manual resume cannot turn an automatic run into a player timer. */
    void begin(long now, boolean manual) {
        boolean eligible = manual && (state != State.PAUSED || playerStarted);
        if (state == State.RUNNING) restart(now);
        else start(now);
        playerStarted = eligible;
    }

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
        playerStarted = false;
        accumulated = 0;
        laps.clear();
        warned = false;
        length = nextLength;
    }

    long elapsed(long now) {
        return accumulated + (state == State.RUNNING ? Math.max(0, now - started) : 0);
    }

    /** Ends a lap and returns how long it took, or nothing when it is no running stopwatch or took no time. */
    OptionalLong lap(long now) {
        if (mode != Mode.STOPWATCH || state != State.RUNNING || laps.size() == MOST_LAPS) return OptionalLong.empty();
        long at = elapsed(now);
        long took = at - (laps.isEmpty() ? 0 : laps.getLast());
        if (took <= 0) return OptionalLong.empty();
        laps.add(at);
        return OptionalLong.of(took);
    }

    /** How long each lap took; what ran after the last one is the last lap once the run is over. */
    List<Long> laps() {
        List<Long> out = new ArrayList<>();
        long before = 0;
        for (long at : laps) {
            out.add(at - before);
            before = at;
        }
        if (state == State.DONE && !laps.isEmpty() && accumulated > before) out.add(accumulated - before);
        return out;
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
