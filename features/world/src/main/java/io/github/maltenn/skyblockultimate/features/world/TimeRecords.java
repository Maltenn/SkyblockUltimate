package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.features.world.RareBook.Owner;
import io.github.maltenn.skyblockultimate.features.world.TimerBook.Ended;
import java.util.List;

record TimeRecords(Tracker tracker) {
    enum Status { FIRST, RECORD, SLOWER, COUNTED }
    record Outcome(Status status, long previous) {}

    Outcome record(Ended e, long now) { return record(e, now, ""); }

    // Scope is the storage prefix. Always update both histories, compare only the selected one.
    Outcome record(Ended e, long now, String scope) {
        RareKind kind = e.kind();
        long previous = best(kind, scope);
        boolean clean = e.owner() == Owner.OWN && e.full() && !e.oneHit() && kind != RareKind.OTHER_RARE;
        if (e.outcome() != TimerBook.Finish.KILLED) return new Outcome(Status.COUNTED, previous);
        for (String prefix : List.of("", StreakBook.term(now))) {
            tracker.add(prefix + (e.owner() == Owner.OTHER ? "helped_" : "kills_") + kind.value, 1);
            if (!clean) continue;
            tracker.add(prefix + "timed_" + kind.value, 1);
            tracker.add(prefix + "fight_ms_" + kind.value, e.fightMillis());
            long old = best(kind, prefix);
            if (old < 0 || e.fightMillis() < old)
                tracker.setLabel(prefix + "best_" + kind.value, e.fightMillis() + ";" + now);
        }
        return new Outcome(!clean ? Status.COUNTED : previous < 0 ? Status.FIRST
                : e.fightMillis() < previous ? Status.RECORD : Status.SLOWER, previous);
    }

    long kills(RareKind kind, String scope, boolean helped) {
        return Math.round(tracker.total(scope + (helped ? "helped_" : "kills_") + kind.value));
    }

    long timed(RareKind kind, String scope) {
        return Math.round(tracker.total(scope + "timed_" + kind.value));
    }

    long average(RareKind kind, String scope) {
        long count = timed(kind, scope);
        return count == 0 || kind == RareKind.OTHER_RARE ? -1
                : Math.round(tracker.total(scope + "fight_ms_" + kind.value) / count);
    }

    long best(RareKind kind, String scope) {
        if (kind == RareKind.OTHER_RARE) return -1;
        String label = tracker.label(scope + "best_" + kind.value).orElse("");
        int split = label.indexOf(';');
        if (split <= 0) return -1;
        try {
            long ms = Long.parseLong(label, 0, split, 10);
            long at = Long.parseLong(label, split + 1, label.length(), 10);
            return ms >= 0 && ms <= 1_800_000 && at >= 0 ? ms : -1;
        } catch (NumberFormatException invalid) {
            return -1;
        }
    }
}
