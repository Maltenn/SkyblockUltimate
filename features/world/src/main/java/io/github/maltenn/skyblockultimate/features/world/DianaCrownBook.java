package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import io.github.maltenn.skyblockultimate.api.track.Tracker;

record DianaCrownBook(Tracker tracker) {
    private long count(String key) {
        return tracker.label(key).flatMap(SavedNumbers::whole).orElse(0L);
    }

    long coins() { return count("term_coins"); }
    long maxed() { return count("term_maxed"); }
    long totalMaxed() { return count("maxed_total"); }

    void advance(int year) {
        if (year <= count("term_year")) return;
        tracker.setLabel("term_year", Integer.toString(year));
        tracker.setLabel("term_coins", "0");
        tracker.setLabel("term_maxed", "0");
    }

    void add(int year, DianaCrownWatch.Gain gain) {
        advance(year);
        tracker.add("coins", gain.coins());
        tracker.setLabel("term_coins", Long.toString(coins() + gain.coins()));
        if (gain.maxed()) {
            tracker.setLabel("term_maxed", Long.toString(maxed() + 1));
            tracker.setLabel("maxed_total", Long.toString(totalMaxed() + 1));
        }
    }
}
