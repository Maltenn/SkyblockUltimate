package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

final class SimonSequence {
    enum State { IDLE, SHOWING, INPUT, DONE }

    /** The device ends after four stages. A longer one is still followed if it ever shows. */
    static final int LAST = 4;
    private static final int MOST = 5;
    private static final long QUIET = 3000, START_CHAIN = 1000;

    private State state = State.IDLE;
    private List<Vec3> previous = List.of();
    private final List<Vec3> steps = new ArrayList<>();
    private record Tie(int start, int end) {}
    private final List<Tie> ties = new ArrayList<>();
    private int progress;
    private boolean repaired, uncertain, offSequence;
    private long first, input, done, heard, lastStart, device = -1;
    private int starts;
    private boolean stopped;
    private final List<Vec3> encore = new ArrayList<>();

    State state() { return state; }
    int stage() { return steps.size(); }
    List<Vec3> sequence() { return List.copyOf(steps); }
    int progress() { return progress; }
    boolean repaired() { return repaired; }
    boolean uncertain() { return uncertain; }
    boolean offSequence() { return offSequence; }
    /** The buttons went away and nothing followed: the device waits for its start button. */
    boolean stopped() { return stopped; }
    long doneAt() { return done; }
    long seconds() { return Math.max(0, done - first) / 1000; }

    Optional<Vec3> next(int ahead) {
        return state == State.INPUT && ahead >= 0 && ahead < stage() - progress
                ? Optional.of(steps.get(progress + ahead)) : Optional.empty();
    }

    void reset(long now) {
        state = State.IDLE;
        steps.clear();
        previous = List.of();
        ties.clear();
        progress = 0;
        repaired = uncertain = offSequence = stopped = false;
        starts = 0;
        device = -1;
        encore.clear();
    }

    /** Somebody completed a device, maybe this one. */
    void deviceDone(long now) { device = now; }

    /** Quick presses on the start button belong together: flashes already seen stay. */
    void started(long now) {
        boolean chain = starts > 0 && now - lastStart <= START_CHAIN && state != State.INPUT && state != State.DONE;
        int count = chain ? starts : 0;
        if (!chain) reset(now);
        starts = count + 1;
        lastStart = now;
    }

    void buttonsGone(long now) {
        if (state == State.DONE) encore.clear();
        if (state == State.SHOWING || state == State.DONE) return;
        heard = now;
        if (state == State.IDLE) first = now;
        previous = sequence();
        steps.clear();
        ties.clear();
        progress = 0;
        repaired = uncertain = offSequence = false;
        state = State.SHOWING;
    }

    void lit(Vec3 cell, long now) {
        if (cell == null) return;
        if (state == State.DONE) {
            encore.add(cell);
            return;
        }
        buttonsGone(now);
        heard = now;
        stopped = false;
        if (stage() < MOST) steps.add(cell);
        else uncertain = true;
    }

    void ambiguous(int count, long now) {
        if (state != State.SHOWING) return;
        uncertain = true;
        ties.add(new Tie(Math.max(0, stage() - count), stage()));
    }

    // The first returning buttons may reveal orientation only after the tied flashes.
    void orderTies(Comparator<Vec3> order, long now) {
        if (state != State.SHOWING) return;
        for (var tie : ties) steps.subList(tie.start(), tie.end()).sort(order);
    }

    void buttonsBack(long now) {
        if (state == State.DONE && !encore.isEmpty() && encore.size() <= MOST) reopen();
        if (state != State.SHOWING || steps.isEmpty()) return;
        int n = previous.size();
        if (n == 0 && starts > 1 && stage() > 1) {
            // Start pressed several times at once: of three flashes the device asks for the last two.
            // Odin (BSD-3, 925f0863) agrees; sources differ on any other count.
            if (stage() == 3) steps.removeFirst();
            else uncertain = true;
        }
        if (n > 0 && stage() == 1) {
            // A lone flash is a new first stage, after a reset or a start by somebody else.
            repaired = false;
        } else if (n > 0 && stage() <= n) {
            // The last flash can be the new step. Never invent it if only the old sequence was seen.
            int matched = 0;
            for (var old : previous) {
                if (matched < stage() && old.equals(steps.get(matched))) matched++;
            }
            boolean reversed = matched == stage() - 1 && previous.contains(steps.getLast())
                    && Collections.frequency(steps, steps.getLast()) <= Collections.frequency(previous, steps.getLast());
            if (matched >= stage() - 1 && !reversed) {
                var last = steps.getLast();
                boolean extra = matched < stage();
                steps.clear();
                steps.addAll(previous);
                if (extra && n < MOST) steps.add(last);
                else uncertain = true;
                repaired = true;
            } else uncertain = true;
        } else if (n > 0 && (stage() != n + 1 || !steps.subList(0, n).equals(previous))) {
            uncertain = true;
        }
        state = State.INPUT;
        input = now;
        starts = 0;
    }

    private void reopen() {
        previous = sequence();
        steps.clear();
        steps.addAll(encore);
        encore.clear();
        ties.clear();
        progress = 0;
        repaired = uncertain = offSequence = false;
        state = State.SHOWING;
    }

    void pressed(Vec3 cell, long now) {
        var expected = next(0);
        if (expected.isEmpty()) return;
        offSequence = !expected.get().equals(cell);
        if (!offSequence && ++progress == stage() && stage() >= LAST) finish(now);
    }

    void tick(long now) {
        if (state == State.INPUT && stage() >= LAST && now - input >= 20_000) finish(now);
        if (state != State.SHOWING || !steps.isEmpty() || now - heard < QUIET) return;
        if (previous.size() >= LAST && device >= input) {
            steps.addAll(previous);
            finish(now);
        } else stopped = true;
    }

    private void finish(long now) {
        state = State.DONE;
        done = now;
    }
}
