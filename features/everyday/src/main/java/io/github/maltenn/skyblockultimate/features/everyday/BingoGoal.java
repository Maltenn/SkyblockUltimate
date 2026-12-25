package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.Optional;

/**
 * One goal as the Bingo Card menu showed it.
 *
 * @param text what to do, on one line
 * @param hidden whether the menu still keeps the goal secret
 * @param hintAt when its next hint comes, in epoch milliseconds, 0 if the menu did not say
 * @param top the player's place among the contributors of a community goal in percent, below 0 if unknown
 * @param topBefore the same on an earlier look, when it was another one
 * @param tier the tier everyone works on in a community goal ("V"), empty if unknown
 */
record BingoGoal(int slot, String name, String text, boolean community, boolean done, boolean hidden, long hintAt,
                 double top, double topBefore, String tier) {
    int row() {
        return slot / 9;
    }

    int column() {
        return slot % 9 - 2;
    }

    BingoGoal finish() {
        return new BingoGoal(slot, name, text, community, true, false, 0, top, topBefore, tier);
    }

    /** Whether a row counts this community goal: it does from tier I on. Empty if the menu did not say. */
    Optional<Boolean> reached() {
        return done ? Optional.of(true) : tier.isEmpty() ? Optional.empty() : Optional.of(!tier.equals("I"));
    }

    /** @param again whether this is a new look at the menu, not a repaint of the open one */
    BingoGoal since(BingoGoal old, boolean again) {
        if (!community || old == null || !old.name.equals(name) || top < 0 || old.top < 0) return this;
        double before = old.top != top ? old.top : again ? -1 : old.topBefore;
        return new BingoGoal(slot, name, text, true, done, hidden, hintAt, top, before, tier);
    }

    static String percent(double value) {
        return value == Math.rint(value) ? Long.toString((long) value) + "%" : value + "%";
    }
}
