package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.track.Tracker;

record DragonBook(Tracker tracker) {
    record Result(double best, boolean improved) {}

    Result record(DragonKind k, double seconds) {
        String key = k.id + "_best";
        double previous = tracker.total(key);
        if (!(seconds >= 1 && seconds <= 300)) return new Result(previous, false);
        tracker.replace(k.id + "_last", seconds);
        boolean improved = previous == 0 || seconds < previous;
        if (improved) tracker.replace(key, seconds);
        return new Result(improved ? seconds : previous, improved);
    }
}
