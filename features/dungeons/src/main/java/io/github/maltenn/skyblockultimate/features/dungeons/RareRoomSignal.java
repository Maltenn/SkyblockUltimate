package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.List;
import java.util.Objects;

/** SkyHanni's five-puzzle hint can precede both the floor and the timer. */
final class RareRoomSignal {
    static final int TRINITY_PUZZLES = 5;
    static final int FRESH_SECONDS = 60;

    private final RunClock run = new RunClock();
    private boolean timed;
    private boolean baseline;
    private boolean fired;
    private boolean restarted;

    /** A new run or a late first timer invalidates any tab values seen so far. */
    boolean sidebar(List<String> lines) {
        boolean known = run.floor() != null;
        boolean next = run.update(lines) && known;
        restarted = next;
        if (next) {
            timed = false;
            fired = false;
            baseline = false;
        }
        if (!timed && run.started()) {
            timed = true;
            baseline = run.seconds() > FRESH_SECONDS;
            return next || baseline;
        }
        return next;
    }

    /** Whether the last sidebar began another run, not just a late first look at this one. */
    boolean restarted() {
        return restarted;
    }

    boolean done() {
        return baseline || fired;
    }

    boolean fire(int puzzles) {
        // RunClock retains elapsed time even if a later sidebar temporarily loses the timer.
        if (done() || puzzles < TRINITY_PUZZLES || run.seconds() > FRESH_SECONDS) return false;
        fired = true;
        return true;
    }

    String floor() {
        return Objects.requireNonNullElse(run.floor(), "");
    }

    long seconds() {
        return run.seconds();
    }
}
