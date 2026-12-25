package io.github.maltenn.skyblockultimate.domain.command;

import io.github.maltenn.skyblockultimate.core.data.IslandInfo;
import java.util.ArrayList;
import java.util.List;

/**
 * Extra destinations from docs/game/islands-events-mayors.md, section 6. Not game text: the words are the
 * warp names players type, checked on 2026-12-21 against the warp words in skysoft WarpAliases.kt, Skyblocker
 * Shortcuts.java and feesh ("warp springs" for Torrhus Springs), and on 2026-12-24 against the Fast Travel menu in
 * our recording 2026-12-14-menus ("golem", "moonglade"; it lists neither "gold" nor "galatea"). "spirit", "soul"
 * and "restless" are warps of NotEnoughUpdates-REPO constants/islands.json. Island ids are ours (data/datasets/islands).
 * The same words stand in features/world warps.csv and features/everyday warp_aliases.csv: WarpCatalogTest compares them.
 */
record WarpCatalog(String warp, List<String> aliases, String island, String name, String requirement, boolean epic) {
    private static final String TRAVEL = """
            private_island|Private Island|home island|Always
            hub|Hub|hub village|Free
            hub|Hub|museum|Museum scroll
            hub|Hub|da|!Dark Auction scroll
            hub|Hub|castle|!Ruins scroll
            hub|Hub|crypt crypts|!Zombie Slayer 4
            hub|Hub|elizabeth|Free
            hub|Hub|taylor|Free
            hub|Hub|wizard_tower wizard wiz tower|Grumblefoot, 11,111 coins
            hub|Hub|carnival|During Carnival
            hub|Hub|stonks|Free
            dungeon_hub|Dungeon Hub|dungeon_hub dungeons dhub dh|Use the portal once
            farming_islands|The Farming Islands|barn farming|Potato 6
            farming_islands|The Farming Islands|desert|Cocoa 5
            farming_islands|The Farming Islands|trapper trap|Talbot, 100 pelts
            farming_islands|The Farming Islands|glowing moby|Moby, 64 Full Chum Bucket and 32 Glowing Mushroom
            the_park|The Park|park trees foraging|Charlie quest
            the_park|The Park|jungle|!Melancholic Viking, 70,000 coins
            the_park|The Park|howl howling_cave|!Soul of the Alpha or Howling Spirit
            the_park|The Park|spirit|!Spirit Cave scroll
            the_park|The Park|soul|!Soul Cave scroll
            galatea|Galatea|galatea moonglade|Visit once
            galatea|Galatea|murkwater murk loch|Mangrove Log 1
            galatea|Galatea|restless|!Restless Cave scroll
            gold_mine|Golemforge|golem gold golemforge|Coal 6
            deep_caverns|Deep Caverns|deep deeper|Redstone 7
            dwarven_mines|Dwarven Mines|dwarves mines dmines|Commission IV or Rusty
            dwarven_mines|Dwarven Mines|forge|Forge
            dwarven_mines|Dwarven Mines|basecamp base camp glacite tunnel tunnels gt|Base Camp
            crystal_hollows|Crystal Hollows|crystals hollows ch|Visit once
            crystal_hollows|Crystal Hollows|nucleus cn nuc|Commission VI or Rusty
            spiders_den|Spider's Den|spider spiders|Spider's Den
            spiders_den|Spider's Den|top nest mound|!Broodmother
            spiders_den|Spider's Den|arachne|!Spider Tamer, 5,000 Spider Essence
            the_end|The End|end|The End
            the_end|The End|drag dragon dragons|!Unstable Dragon, 250 Dragon Weight
            the_end|The End|void sepulture|!Enderman Slayer 4
            crimson_isle|Crimson Isle|isle crimson nether ci|Glowstone Dust 4
            crimson_isle|Crimson Isle|smold smoldering smoldering_tomb|!Blaze Slayer 4
            crimson_isle|Crimson Isle|kuudra skull|!Kuudra scroll
            crimson_isle|Crimson Isle|wasteland|Unavailable outside Bingo
            crimson_isle|Crimson Isle|scarleton|Unavailable outside Bingo
            crimson_isle|Crimson Isle|dragontail|Unavailable outside Bingo
            garden|The Garden|garden|SkyBlock Level 5
            jerrys_workshop|Jerry's Workshop|jerry winter workshop|Winter only
            the_rift|The Rift|rift the_rift|The Rift
            backwater_bayou|Backwater Bayou|bayou backwater|Backwater Bayou
            torrhus_canyon|Torrhus Canyon|torrhus canyon torrhus_canyon|Torrhus Canyon
            torrhus_canyon|Torrhus Canyon|springs spring|Torrhus Canyon
            torrhus_canyon|Torrhus Canyon|safari|Critter Safari Entrance
            lotus_atoll|Lotus Atoll|lotus atoll|Lotus Atoll
            """;

    static List<WarpCatalog> merge(List<IslandInfo> islands) {
        List<WarpCatalog> result = new ArrayList<>();
        for (String line : TRAVEL.lines().toList()) {
            String[] row = line.split("[|]");
            List<String> names = List.of(row[2].split(" "));
            result.add(new WarpCatalog(names.getFirst(), names.subList(1, names.size()), row[0], row[1],
                    row[3].replace("!", ""), row[3].startsWith("!")));
        }
        for (IslandInfo info : islands) {
            if (info.warp().isEmpty()) continue;
            String id = info.warp().get();
            boolean found = false;
            for (int i = 0; i < result.size(); i++) {
                WarpCatalog old = result.get(i);
                boolean match = old.warp.equals(id) || old.aliases.contains(id);
                found |= match;
                if (match || old.island.equals(info.id().value())) {
                    result.set(i, new WarpCatalog(old.warp, old.aliases, info.id().value(), info.name(),
                            old.requirement, old.epic));
                }
            }
            if (!found) result.add(new WarpCatalog(id, List.of(), info.id().value(), info.name(), "", false));
        }
        return List.copyOf(result);
    }
}
