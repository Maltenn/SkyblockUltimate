package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * What one can do for coins, with the counters that belong to it. Several counters are one activity where nobody can do
 * one without the others: pests come while farming, so an hour of farming earned both.
 *
 * <p>A counter alone is no clock. A slayer boss, a dragon or a run credits its coins in one moment, minutes after the
 * last ones, and {@link io.github.maltenn.skyblockultimate.api.track.Tracker#activeTime} leaves every gap over three minutes out. So each activity says
 * here what shows that the player is at it, and how long a gap still belongs to it.
 */
enum PayActivity {
    SLAYER("Slayer", "minecraft:iron_sword", 10, "after quest fees", "Drops and coins of the quests",
            feed("slayer", "profit", "kills")),
    DRAGONS("Dragons", "minecraft:dragon_head", 10, "after eyes", "Dragon loot. Zealots for the eyes are not in it",
            feed("dragon_profit", "profit", "fights")),
    KUUDRA("Kuudra", "minecraft:magma_cream", 5, "after keys", "Chests you opened. The way to the next run counts as time",
            feed("combat.kuudra_profit", "profit")),
    DUNGEONS("Dungeons", "minecraft:wither_skeleton_skull", 5, "after chest costs",
            "Chests you opened. The time is every run, also one whose chests still wait at Croesus",
            feed("dungeon_chests", "profit")),
    GHOSTS("Ghosts", "minecraft:creeper_head", 3, "before costs", "Drops and coins", feed("ghosts", "profit", "kills")),
    NODES("Ender Nodes", "minecraft:end_stone", 3, "before costs", "What the nodes hold", feed("ender_nodes", "coins", "nodes")),
    FISHING("Fishing", "minecraft:fishing_rod", 3, "after bait", "Catches and sea creatures",
            new Feed("fishing_profit", "coins", "cost", List.of("casts"))),
    FARMING("Farming", "minecraft:wheat", 5, "after sprays and visitor items", "Crops, pests and visitors",
            feed("garden.income", "coins"), feed("garden_pest_profit", "profit", "kills"),
            feed("garden_visitors", "profit", "accepted")),
    FORAGING("Foraging", "minecraft:oak_log", 3, "before costs", "Wood and Tree Gifts",
            feed("foraging_wood", "coins", "logs"), feed("foraging.tree_gifts", "coins", "gifts")),
    HUNTING("Hunting", "minecraft:lead", 5, "before costs", "Shards you found", feed("foraging_shards", "coins", "all")),
    DWARVEN("Dwarven Mines", "minecraft:prismarine", 5, "before costs",
            "Ores, gemstones, chests and Dark Monoliths. Excludes commissions and powder",
            feed("mining_monolith", "coins")),
    HOLLOWS("Crystal Hollows", "minecraft:amethyst_shard", 5, "after run items",
            "Ores, gemstones, chests and Nucleus runs. Excludes commissions and powder",
            feed("mining_nucleus_profit", "coins", "runs")),
    TUNNELS("Glacite Tunnels", "minecraft:blue_ice", 5, "after corpse keys and scrap",
            "Ores, gemstones, chests, corpses and fossils. Excludes commissions and powder",
            new Feed("mining_corpse", "coins", "powder_coins", List.of()),
            new Feed("mining_fossil_profit", "coins", "powder_coins", List.of("excavations"))),
    DIANA("Diana", "minecraft:golden_shovel", 5, "before costs", "Burrows and creatures", feed("diana_loot", "value", "events"));

    /**
     * @param costs a counter to take off, null where the coins are after costs already
     * @param signs counters that show the player at it without a coin
     */
    record Feed(String tracker, String coins, String costs, List<String> signs) {}

    /** Mining's counters do not say where: the island of the moment does. */
    static final List<Feed> MINING = List.of(feed("mining_ore", "coins", "units"),
            feed("mining_gem", "coins"), feed("mining_chest_loot", "coins", "chests"));

    /** The longest gap in minutes that still is one stretch of it. */
    final int gap;
    final String title;
    final String icon;
    /** Which costs are taken off already, or that none are. */
    final String costs;
    final String counted;
    final List<Feed> feeds;

    PayActivity(String title, String icon, int gap, String costs, String counted, Feed... feeds) {
        this.title = title;
        this.icon = icon;
        this.gap = gap;
        this.costs = costs;
        this.counted = counted;
        this.feeds = List.of(feeds);
    }

    private static Feed feed(String tracker, String coins, String... signs) {
        return new Feed(tracker, coins, null, List.of(signs));
    }

    String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    static Optional<PayActivity> of(String id) {
        for (PayActivity activity : values()) if (activity.id().equals(id)) return Optional.of(activity);
        return Optional.empty();
    }

    /** Every activity a tracker counts for. */
    static List<PayActivity> with(String tracker) {
        if (MINING.stream().anyMatch(feed -> feed.tracker().equals(tracker))) return List.of(DWARVEN, HOLLOWS, TUNNELS);
        return Stream.of(values()).filter(a -> a.feeds.stream().anyMatch(feed -> feed.tracker().equals(tracker))).toList();
    }

    /** The activity whose island this is: being there and awake is doing it. Fishing in the Hollows is not. */
    static Optional<PayActivity> at(String island, boolean fishing) {
        return switch (island) {
            case "dungeon" -> Optional.of(DUNGEONS);
            case "kuudras_hollow" -> Optional.of(KUUDRA);
            case "crystal_hollows" -> fishing ? Optional.empty() : Optional.of(HOLLOWS);
            case "glacite_mineshafts" -> Optional.of(TUNNELS);
            default -> Optional.empty();
        };
    }
}
