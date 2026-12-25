package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import java.util.Optional;

/**
 * How far the player is in the Catacombs, as far as we have seen it.
 *
 * @param level Catacombs level, -1 while unknown
 * @param xp all Catacombs XP, -1 while only the level is known
 * @param cleared the highest floor known to be cleared, by its place in {@link FloorLadder}, or -1
 * @param floor the floor last cleared, empty for none
 * @param perClear what recent clears of that floor gave, 0 for unknown
 * @param bonus daily bonus clears left, as far as we saw today's clears
 * @param opened a floor the last clear opened, empty for none
 */
record CataProgress(int level, double xp, int cleared, String floor, double perClear, int bonus, String opened) {
    static final ValueKey<CataProgress> KEY = ValueKey.of("dungeon.cata_progress", CataProgress.class);
    /** Source: Minecraft Wiki, Catacombs (899876); Skyblocker's profile viewer counts the same five, per UTC day. */
    static final int DAILY = 5;
    private static final int MOST = 999;

    /** Something to do for a floor: {@code F6 needs}, {@code Cata 19 · ~24 F5 clears}. */
    record Step(String floor, String needs) {}

    /** The next floor that the level still locks. */
    Optional<Step> next() {
        int index = level < 0 ? -1 : FloorLadder.locked(level);
        if (index < 0) return Optional.empty();
        int needed = FloorLadder.level(index);
        String more = cleared < index - 1 ? clear(index - 1) : clears(needed);
        return Optional.of(new Step(FloorLadder.FLOORS.get(index), "Cata " + needed + (more.isEmpty() ? "" : " · " + more)));
    }

    /** {@code ~24 F5 clears} to a level, or nothing when it cannot be said. */
    String clears(int target) {
        double left = FloorLadder.total(target) - xp;
        if (xp < 0 || perClear <= 0 || left <= 0) return "";
        int count = (int) Math.min(MOST + 1, Math.ceil(left / perClear));
        return count > MOST ? "" : "~" + count + " " + floor + (count == 1 ? " clear" : " clears");
    }

    static String clear(int index) {
        return FloorLadder.FLOORS.get(index).equals("E") ? "Entrance clear" : FloorLadder.FLOORS.get(index) + " clear";
    }
}
