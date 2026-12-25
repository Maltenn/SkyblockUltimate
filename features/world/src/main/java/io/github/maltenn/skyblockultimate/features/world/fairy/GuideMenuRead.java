package io.github.maltenn.skyblockultimate.features.world.fairy;

import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.Collectors;

/** @param other the souls found that belong to no island; there once the whole guide is */
record GuideMenuRead(Map<String, Count> counts, int skipped, OptionalInt other) {
    record Count(int found, int total) {}

    /** The names Hypixel gave these islands, as in SkyHanni's IslandType, and since 0.28 as the live guide writes them. */
    private static final Map<String, String> NAMES = Map.ofEntries(
            Map.entry("Hub", "hub"), Map.entry("The Park", "foraging_1"),
            Map.entry("The Farming Islands", "farming_1"), Map.entry("Golemforge", "mining_1"),
            Map.entry("Deep Caverns", "mining_2"), Map.entry("Dwarven Mines", "mining_3"),
            Map.entry("Spider's Den", "combat_1"), Map.entry("The End", "combat_3"),
            Map.entry("Crimson Isle", "crimson_isle"), Map.entry("Dungeon Hub", "dungeon_hub"),
            Map.entry("Jerry's Workshop", "winter"), Map.entry("The Rift", "rift"),
            Map.entry("Moonglade Marsh", "foraging_2"), Map.entry("Torrhus Canyon", "foraging_3"),
            Map.entry("Crystal Hollows", "crystal_hollows"), Map.entry("Backwater Bayou", "fishing_1"),
            Map.entry("Safari", "safari"), Map.entry("Lotus Atoll", "lotus_atoll"));
    /** Other names of the same places, two of them from before 0.28. */
    private static final Map<String, String> OTHER_NAMES = Map.of("Gold Mine", "mining_1", "Galatea", "foraging_2",
            "Critter Safari", "safari");
    private static final Map<String, String> BY_ID = NAMES.entrySet().stream()
            .collect(Collectors.toUnmodifiableMap(entry -> Islands.id(entry.getValue()), Map.Entry::getKey));

    static String name(String id) {
        return BY_ID.getOrDefault(id, id);
    }

    private static final int GOLD = 0xFFAA00;

    /** How many souls are still missing behind an icon of the guide, places without an island too. Nothing when done. */
    static Optional<SlotDecoration> missing(MenuItem item, Menu menu) {
        if (!menu.type().equals("fairy_souls") || item.lore().isEmpty()) return Optional.empty();
        var match = FairySoulPatterns.ISLAND.compiled().matcher(item.lore().getFirst());
        if (!match.matches() || match.group("found").length() > 4 || match.group("total").length() > 4) return Optional.empty();
        int left = Integer.parseInt(match.group("total")) - Integer.parseInt(match.group("found"));
        return left > 0 ? Optional.of(SlotDecoration.text(Integer.toString(left), GOLD)) : Optional.empty();
    }

    /** How many souls Tia has, from the Fairy Souls task of "Ways to Level Up". */
    static OptionalInt handed(Menu menu) {
        if (!menu.type().equals("xp_tasks")) return OptionalInt.empty();
        for (var item : menu.items()) {
            if (!item.name().equals("Fairy Souls")) continue;
            int souls = 0, each = 0;
            for (String line : item.lore()) {
                var rate = FairySoulPatterns.RATE.compiled().matcher(line.strip());
                if (rate.matches()) {
                    souls = Integer.parseInt(rate.group("souls"));
                    each = Integer.parseInt(rate.group("xp"));
                    continue;
                }
                var progress = FairySoulPatterns.HANDED.compiled().matcher(line.strip());
                if (each > 0 && progress.matches())
                    return OptionalInt.of(Integer.parseInt(progress.group("xp").replace(",", "")) / each * souls);
            }
        }
        return OptionalInt.empty();
    }

    static GuideMenuRead read(Menu menu) {
        if (!menu.type().equals("fairy_souls")) return new GuideMenuRead(Map.of(), 0, OptionalInt.empty());
        Map<String, Count> counts = new HashMap<>();
        int skipped = 0;
        var other = OptionalInt.empty();
        for (var item : menu.items()) {
            if (item.slot() >= menu.slots() || item.itemId().endsWith("glass_pane") || item.lore().isEmpty()
                    || item.name().equals("Go Back") || item.name().equals("Close")) continue;
            var match = FairySoulPatterns.ISLAND.compiled().matcher(item.lore().getFirst());
            if (!match.matches()) continue;
            String mode = NAMES.getOrDefault(item.name(), OTHER_NAMES.get(item.name()));
            try {
                int found = Integer.parseInt(match.group("found"));
                int total = Integer.parseInt(match.group("total"));
                if (item.name().equals("Miscellaneous")) other = OptionalInt.of(found);
                else if (mode == null || found > total || total == 0) skipped++;
                else counts.put(Islands.id(mode), new Count(found, total));
            } catch (NumberFormatException overflow) {
                skipped++;
            }
        }
        return new GuideMenuRead(Map.copyOf(counts), skipped, other);
    }
}
