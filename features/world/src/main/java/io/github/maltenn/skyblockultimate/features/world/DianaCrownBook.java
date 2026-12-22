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
    /** Coins of the last finished term, or 0. */
    long lastTerm() { return count("past_coins"); }
    /** Profile coins since the last profile reset; the raw counter keeps running for the session. */
    long total() { return Math.max(0, (long) tracker.total("coins") - count("total_from")); }

    void resetTerm() {
        tracker.setLabel("term_coins", "0");
        tracker.setLabel("term_maxed", "0");
    }

    void resetTotal() {
        tracker.setLabel("total_from", Long.toString((long) tracker.total("coins")));
        tracker.setLabel("maxed_total", "0");
    }

    void advance(int year) {
        if (year <= count("term_year")) return;
        if (coins() > 0) tracker.setLabel("past_coins", Long.toString(coins()));
        tracker.setLabel("term_year", Integer.toString(year));
        resetTerm();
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
