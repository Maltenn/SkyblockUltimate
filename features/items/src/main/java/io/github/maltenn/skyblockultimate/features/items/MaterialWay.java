package io.github.maltenn.skyblockultimate.features.items;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * One way to get a missing material.
 *
 * @param name where or whom from, {@code Coal Mine} or {@code Coal Minion VII}
 * @param how what it takes, {@code Mine} or {@code 1,234 kills}
 * @param island our id, empty for anywhere
 * @param place what {@code /sbu area} finds, or empty
 * @param hours until the player has all of it, {@link Double#NaN} when nothing says how long
 * @param yield items for one kill, 0 for everything that is no mob
 * @param open whether the player can do it, as far as we know
 * @param easy worth a trip for it without knowing how long it takes
 * @param facts small lines for the details
 */
record MaterialWay(Kind kind, String name, String how, String island, String place, String icon, double hours, double yield,
                   boolean open, boolean easy, List<String> facts) {
    enum Kind { GATHER, SHOP, MOB, TRADE, MINION }

    /** @param warp the word after {@code /warp}, empty where none leads */
    record Island(String name, String warp) {}

    static final String HOME = "private_island", GARDEN = "garden";
    private static final Map<String, Island> ISLANDS = Map.ofEntries(
            Map.entry(HOME, new Island("Your island", "home")), Map.entry(GARDEN, new Island("Garden", "garden")),
            Map.entry("hub", new Island("Hub", "hub")), Map.entry("dungeon_hub", new Island("The Catacombs", "dungeon_hub")),
            Map.entry("farming_islands", new Island("The Farming Islands", "barn")), Map.entry("the_park", new Island("The Park", "park")),
            Map.entry("galatea", new Island("Galatea", "moonglade")), Map.entry("torrhus_canyon", new Island("Torrhus Canyon", "torrhus")),
            Map.entry("safari", new Island("Critter Safari", "safari")),
            Map.entry("gold_mine", new Island("Gold Mine", "golem")), Map.entry("deep_caverns", new Island("Deep Caverns", "deep")),
            Map.entry("dwarven_mines", new Island("Dwarven Mines", "dwarves")), Map.entry("crystal_hollows", new Island("Crystal Hollows", "crystals")),
            Map.entry("glacite_mineshafts", new Island("Glacite Mineshafts", "")), Map.entry("spiders_den", new Island("Spider's Den", "spider")),
            Map.entry("the_end", new Island("The End", "end")), Map.entry("crimson_isle", new Island("Crimson Isle", "isle")),
            Map.entry("backwater_bayou", new Island("Backwater Bayou", "bayou")), Map.entry("lotus_atoll", new Island("Lotus Atoll", "lotus")),
            Map.entry("jerrys_workshop", new Island("Jerry's Workshop", "jerry")), Map.entry("the_rift", new Island("The Rift", "rift")));

    static Map<String, Island> islands() { return ISLANDS; }

    static Optional<Island> island(String id) { return Optional.ofNullable(ISLANDS.get(id)); }

    static String title(String id) { return id.isEmpty() ? "Anywhere" : island(id).map(Island::name).orElse(id.replace('_', ' ')); }

    /** The id of an island as the drop tables write it, empty for one that is none. */
    static String byName(String name) {
        if (name.equals("Private Island")) return HOME;
        return ISLANDS.entrySet().stream().filter(e -> e.getValue().name().equals(name)).map(Map.Entry::getKey).findFirst().orElse("");
    }

    boolean timed() { return !Double.isNaN(hours); }
    /** Takes the player along; a minion works alone. */
    boolean trip() { return kind != Kind.MINION; }

    String time() { return !timed() ? "" : hours <= 0 ? "Now" : MinionDetails.hours(hours); }
}
