package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.track.Tracker;

/** One target in a tracker namespace, e.g. rng.slayer.zombie or a future rng.dungeon.f7. */
record RngMeter(String drop, String itemId, long xp, long goal, long gained, long samples) {
    static final RngMeter EMPTY = new RngMeter("", "", 0, 0, 0, 0);

    static RngMeter load(Tracker tracker) {
        return new RngMeter(tracker.label("drop").orElse(""), tracker.label("item").orElse(""),
                (long) tracker.total("xp"), (long) tracker.total("goal"),
                (long) tracker.total("gained"), (long) tracker.total("samples"));
    }

    void save(Tracker tracker) {
        tracker.setLabel("drop", drop);
        tracker.setLabel("item", itemId);
        tracker.add("xp", xp - tracker.total("xp"));
        tracker.add("goal", goal - tracker.total("goal"));
        tracker.add("gained", gained - tracker.total("gained"));
        tracker.add("samples", samples - tracker.total("samples"));
    }

    RngMeter select(String name, String id, long stored, long required) {
        return new RngMeter(name, id, stored, required, gained, samples);
    }

    /** Nothing is selected. What one boss gives is still known. */
    RngMeter unselected() {
        return new RngMeter("", "", xp, 0, gained, samples);
    }

    RngMeter afterBoss(long stored, boolean baselineKnown) {
        // A reset, duplicate line or capped last kill isn't a measurement of XP per boss.
        boolean sample = baselineKnown && stored > xp && (goal == 0 || stored < goal);
        // The last boss alone: a tier gives up to five times the tier below, so an average over old bosses is wrong
        // for a long time after a change of tier, of mayor or of the party.
        return new RngMeter(drop, itemId, stored, goal, sample ? stored - xp : gained, sample ? 1 : samples);
    }

    double percent() {
        return goal > 0 ? Math.min(100, 100.0 * xp / goal) : 0;
    }

    long bossesLeft() {
        if (goal > 0 && xp >= goal) {
            return 0;
        }
        return goal > 0 && gained > 0 && samples > 0
                ? (long) Math.ceil((goal - xp) * (double) samples / gained) : -1;
    }
}
