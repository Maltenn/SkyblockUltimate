package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.ArrayList;
import java.util.List;

/**
 * Tick offsets stay relative to the original dialogue even across Goldor's countdown. His cycle
 * runs from his greeting, and from the end of the countdown only until that greeting is seen.
 */
final class TickPhase {
    enum Kind { IDLE, STORM, GOLDOR_START, GOLDOR, NECRON_START, DONE }
    enum Edge { CYCLE, WARN, COUNTDOWN_DONE }
    record Change(Edge kind, long index) {}
    record Summary(Kind kind, long ticks, long realMillis, long lagMillis) {}

    private Kind kind = Kind.IDLE;
    private long storm = 20, delay = 64, goldor = 60, necron = 60, warn;
    private long anchor, offset, realOffset, real, cycles, warned;
    private double ticks, cycle, origin, greeted;
    private boolean estimated;
    private Summary countdown;

    void configure(long stormCycle, long goldorStart, long goldorCycle, long necronStart, long warnTicks) {
        storm = stormCycle;
        delay = goldorStart;
        goldor = goldorCycle;
        necron = necronStart;
        warn = warnTicks;
    }

    void start(Kind next, long anchorMillis, boolean fallback) {
        kind = next;
        anchor = anchorMillis;
        estimated = fallback;
        offset = realOffset = real = cycles = warned = 0;
        ticks = cycle = origin = 0;
        greeted = -1;
        countdown = null;
    }

    /** Goldor's greeting arrived this many ticks after the anchor. Only the first one counts. */
    void greet(double elapsed) {
        if (kind == Kind.GOLDOR_START && greeted < 0) greeted = elapsed;
        if (kind != Kind.GOLDOR || !estimated) return;
        estimated = false;
        origin = elapsed;
        cycle = cycles = warned = 0;
    }

    List<Change> update(double elapsed) {
        return update(elapsed, Math.round(elapsed * 50));
    }

    // Real elapsed time is bookkeeping only. It never decides when an edge fires.
    List<Change> update(double elapsed, long elapsedMillis) {
        if (kind == Kind.IDLE || kind == Kind.DONE || kind == Kind.NECRON_START && countdown != null) {
            return List.of();
        }
        ticks = Math.max(0, elapsed - offset);
        real = Math.max(0, elapsedMillis - realOffset);
        var changes = new ArrayList<Change>(2);
        if (kind == Kind.GOLDOR_START || kind == Kind.NECRON_START) {
            if (ticks < length()) return List.of();
            offset = length();
            realOffset = Math.max(0, real - Math.round((ticks - offset) * 50));
            countdown = new Summary(kind, offset, realOffset, realOffset - offset * 50);
            changes.add(new Change(Edge.COUNTDOWN_DONE, 0));
            if (kind == Kind.NECRON_START) {
                ticks = offset;
                real = realOffset;
                return changes;
            }
            kind = Kind.GOLDOR;
            estimated = greeted < 0;
            origin = estimated ? offset : greeted;
            ticks -= offset;
            real -= realOffset;
        }
        // A delayed sample may rewind the meter. Never replay an edge already delivered.
        cycle = Math.max(0, elapsed - origin);
        long index = (long) (cycle / length());
        if (index > cycles) {
            cycles = index;
            changes.add(new Change(Edge.CYCLE, index));
        }
        if (kind == Kind.GOLDOR && warn > 0 && index == cycles && index + 1 > warned
                && ticksToNext() <= warn) {
            warned = index + 1;
            changes.add(new Change(Edge.WARN, warned));
        }
        return changes;
    }

    private long length() {
        return switch (kind) {
            case STORM -> storm;
            case GOLDOR_START -> delay;
            case GOLDOR -> goldor;
            case NECRON_START -> necron;
            default -> 0;
        };
    }

    private double position() {
        return switch (kind) {
            case STORM, GOLDOR -> cycle % length();
            default -> ticks;
        };
    }

    long ticksToNext() { return Math.max(0, (long) Math.ceil(length() - position())); }
    float progress() { return length() == 0 ? 1 : (float) Math.min(1, position() / length()); }
    long cycles() { return cycles; }
    long anchorMillis() { return anchor; }
    Kind kind() { return kind; }
    boolean estimated() { return estimated; }
    Summary countdown() { return countdown; }

    Summary summary() {
        return new Summary(kind, (long) ticks, real, real - Math.round(ticks * 50));
    }

    Summary end() {
        Summary result = summary();
        start(kind == Kind.NECRON_START ? Kind.DONE : Kind.IDLE, 0, false);
        return result;
    }
}
