package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

final class SimonSequence {
    enum State { IDLE, SHOWING, INPUT, DONE }

    /** Four since SkyBlock 0.27.2 (October 2026), five before. */
    static final int STAGES = 4;

    private State state = State.IDLE;
    private List<Vec3> previous = List.of();
    private final List<Vec3> steps = new ArrayList<>();
    private record Tie(int start, int end) {}
    private final List<Tie> ties = new ArrayList<>();
    private int progress;
    private boolean repaired, uncertain, offSequence;
    private long first, input, done;

    State state() { return state; }
    int stage() { return steps.size(); }
    List<Vec3> sequence() { return List.copyOf(steps); }
    int progress() { return progress; }
    boolean repaired() { return repaired; }
    boolean uncertain() { return uncertain; }
    boolean offSequence() { return offSequence; }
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
        repaired = uncertain = offSequence = false;
    }

    void started(long now) { reset(now); }

    void buttonsGone(long now) {
        if (state == State.SHOWING || state == State.DONE) return;
        if (state == State.IDLE) first = now;
        previous = sequence();
        steps.clear();
        ties.clear();
        progress = 0;
        repaired = uncertain = offSequence = false;
        state = State.SHOWING;
    }

    void lit(Vec3 cell, long now) {
        if (cell == null || state == State.DONE) return;
        buttonsGone(now);
        if (stage() < STAGES) steps.add(cell);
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
        if (state != State.SHOWING || steps.isEmpty()) return;
        int n = previous.size();
        if (n > 0 && stage() <= n) {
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
                if (extra && n < STAGES) steps.add(last);
                else uncertain = true;
                repaired = true;
            } else uncertain = true;
        } else if (n > 0 && (stage() != n + 1 || !steps.subList(0, n).equals(previous))) {
            uncertain = true;
        }
        state = State.INPUT;
        input = now;
    }

    void pressed(Vec3 cell, long now) {
        var expected = next(0);
        if (expected.isEmpty()) return;
        offSequence = !expected.get().equals(cell);
        if (!offSequence && ++progress == STAGES) finish(now);
    }

    void tick(long now) {
        if (state == State.INPUT && stage() == STAGES && now - input >= 20_000) finish(now);
    }

    private void finish(long now) {
        state = State.DONE;
        done = now;
    }
}
