package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.dungeons.LividColors.Signal;
import java.util.*;

final class LividPick {
    enum State { WAITING, FOUND, HELD, UNSURE }
    record Candidate(int id, OptionalInt tagColour, Vec3 position, Optional<Box> box, boolean enderman) {
        LividColors color() {
            return tagColour.isPresent() ? LividColors.fromRgb(tagColour.getAsInt()) : null;
        }
    }

    private State state = State.WAITING;
    private Signal previous;
    private Candidate picked;
    private Integer lastFound;
    private Integer previousPick;
    private long foundAt, holdMillis = 3000;
    private int matches;
    private boolean changed;

    void holdSeconds(long seconds) { holdMillis = seconds * 1000; }

    void update(Signal signal, List<Candidate> livids, long now) {
        changed = false;
        matches = 0;
        picked = null;
        if (signal == null) {
            reset();
            return;
        }
        boolean same = signal.equals(previous);
        previous = signal;
        Candidate prior = null;
        Candidate match = null;
        for (var mob : livids) {
            if (mob.enderman()) continue;
            boolean known = same && lastFound != null && mob.id() == lastFound;
            if (known) prior = mob;
            if (mob.tagColour().isPresent() && signal.accepted().contains(mob.color())) {
                matches++;
                if (known || match == null) match = mob;
            }
        }
        if (matches == 1 || match != null && match == prior) {
            state = State.FOUND;
            picked = match;
            changed = previousPick != null && previousPick != picked.id();
            previousPick = picked.id();
            lastFound = picked.id();
            foundAt = now;
        } else if (matches == 0 && prior != null && now - foundAt < holdMillis) {
            state = State.HELD;
            picked = prior;
        } else {
            state = State.UNSURE;
            if (!same) lastFound = null;
        }
    }

    Candidate picked() { return picked; }
    OptionalInt pickedId() { return picked == null ? OptionalInt.empty() : OptionalInt.of(picked.id()); }
    State state() { return state; }
    int matches() { return matches; }
    boolean changed() { return changed; }

    void reset() {
        previous = null;
        previousPick = null;
        picked = null;
        lastFound = null;
        state = State.WAITING;
        matches = 0;
        changed = false;
    }
}
