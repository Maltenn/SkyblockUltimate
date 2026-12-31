package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** What a player can be busy with, see {@link Doing}. */
@Experimental
public enum Activity {
    COMMISSIONS("Commissions", "minecraft:writable_book", 10, "dwarven_mines", "crystal_hollows", "glacite_mineshafts"),
    MINING("Mining", "minecraft:diamond_pickaxe", 5, "dwarven_mines", "crystal_hollows", "glacite_mineshafts", "gold_mine",
            "deep_caverns", "the_end", "crimson_isle"),
    TREES("Trees", "minecraft:golden_axe", 5, "the_park", "galatea", "torrhus_canyon"),
    HIVES("Honeyhives", "minecraft:honeycomb", 30, "torrhus_canyon"),
    CRITTERS("Critters", "minecraft:lead", 5, "galatea", "torrhus_canyon", "safari", "lotus_atoll"),
    FARMING("Farming", "minecraft:golden_hoe", 5, "garden", "farming_islands"),
    FISHING("Fishing", "minecraft:fishing_rod", 5, "backwater_bayou", "lotus_atoll", "crimson_isle", "galatea", "jerrys_workshop",
            "hub", "crystal_hollows", "spiders_den", "the_park", "torrhus_canyon"),
    COMBAT("Combat", "minecraft:diamond_sword", 5, "crimson_isle", "the_end", "spiders_den", "hub", "the_park", "deep_caverns"),
    DIANA("Diana", "minecraft:golden_shovel", 10, "hub"),
    SOULS("Souls", "minecraft:nether_star", 30, "hub", "the_park", "farming_islands", "spiders_den", "the_end", "the_rift",
            "gold_mine", "deep_caverns", "galatea"),
    QUESTS("Quests", "minecraft:book", 10, "the_park"),
    DUNGEONS("Dungeons", "minecraft:wither_skeleton_skull", 5, "dungeon_hub", "dungeon");

    private final String title;
    private final String icon;
    private final int minutes;
    private final Set<String> islands;

    Activity(String title, String icon, int minutes, String... islands) {
        this.title = title;
        this.icon = icon;
        this.minutes = minutes;
        this.islands = Set.of(islands);
    }

    /** The word for it, as in {@code /sbu doing trees}. */
    public String id() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }

    public String title() {
        return title;
    }

    public String icon() {
        return icon;
    }

    /** How long after the last sign of it the player still counts as busy with it. */
    public int minutes() {
        return minutes;
    }

    /** Whether this island (our id, {@link Islands#id}) is a usual place for it. It can be done elsewhere too. */
    public boolean usual(String island) {
        return islands.contains(island);
    }

    public static Optional<Activity> of(String text) {
        String word = text.strip().replace(' ', '_');
        return Arrays.stream(values()).filter(a -> a.id().equalsIgnoreCase(word) || a.title.replace(' ', '_').equalsIgnoreCase(word))
                .findFirst();
    }

    /** All of them, those usual on this island first. */
    public static List<Activity> on(String island) {
        return Arrays.stream(values()).sorted(java.util.Comparator.comparing((Activity a) -> !a.usual(island))).toList();
    }
}
