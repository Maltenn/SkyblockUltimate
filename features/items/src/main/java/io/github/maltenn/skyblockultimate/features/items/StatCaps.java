package io.github.maltenn.skyblockultimate.features.items;

import java.util.HashMap;
import java.util.Map;

/**
 * How much more of a stat still counts for one player with one piece of gear, for the stats that stop at a number.
 * A stat that is not in here counts in full: it has no cap, or nobody knows how much of it the player has.
 *
 * @param rooms by stat, only where the player's own number is known
 * @param unread whether the player's numbers would be known after a look at the stats menu
 */
record StatCaps(Map<String, Room> rooms, boolean unread) {
    static final StatCaps NONE = new StatCaps(Map.of(), false);
    static final StatCaps UNREAD = new StatCaps(Map.of(), true);

    /** Sea Creature Chance is the chance itself (docs/game/guides/fishing.md, there also Trophy Chance). */
    static final Map<String, Double> FIXED = Map.of("sea_creature_chance", 100.0, "trophy_chance", 150.0,
            // "Stat Cap: 500 Magic Find", live recording 2026-12-14, Your Stats Breakdown.
            "magic_find", 500.0, "crit_chance", 100.0,
            "attack_speed", DamageModel.SPEED_CAP, "ferocity", DamageModel.FEROCITY_CAP);

    /**
     * @param cap where the stat stops
     * @param left how much is missing until then, below zero for what goes to waste already
     */
    record Room(double cap, double left) {
        /** What is left of a change, also of a loss, of which the waste takes the first part. */
        double counts(double amount) {
            return Math.min(left, amount) - Math.min(left, 0);
        }
    }

    StatCaps {
        rooms = Map.copyOf(rooms);
    }

    /** @param have what the player has of each stat, the piece included */
    static StatCaps of(Map<String, Double> have, double speedCap) {
        var rooms = new HashMap<String, Room>();
        have.forEach((stat, amount) -> {
            Double cap = stat.equals("fishing_speed") ? (Double) speedCap : FIXED.get(stat);
            if (cap != null) rooms.put(stat, new Room(cap, cap - amount));
        });
        return new StatCaps(rooms, false);
    }

    StatCaps without(String stat) {
        if (!rooms.containsKey(stat)) return this;
        var rest = new HashMap<>(rooms);
        rest.remove(stat);
        return new StatCaps(rest, unread);
    }
}
