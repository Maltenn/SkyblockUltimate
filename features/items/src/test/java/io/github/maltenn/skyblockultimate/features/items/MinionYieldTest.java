package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.items.MinionTable.Minion;
import io.github.maltenn.skyblockultimate.features.items.MinionYield.Setup;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MinionYieldTest {
    private static Minion minion(String name) { return MinionTable.find(name + " Minion").orElseThrow(); }

    private static Setup compacted(int tier) { return new Setup(tier, "", Set.of(MinionYield.COMPACTOR), 0); }

    /** 86,400 s / (2 x 7 s) = 6,171.4 cobblestone at XI. 960 fit without a compactor, which is 3.7 hours. */
    @Test
    void aStorageFillsAndTheRestIsLost() {
        var day = MinionYield.day(minion("Cobblestone"), new Setup(11), 24);
        assertEquals(6171.43, day.harvests(), 0.01);
        assertEquals(960, day.items().get("COBBLESTONE"), 1e-6);
        assertEquals(960 / 6171.43 * 24, day.fullAfter(), 0.001);
        assertEquals(1920, MinionYield.day(minion("Cobblestone"), new Setup(11), 12).items().get("COBBLESTONE"), 1e-6);
        // Three more slots of a Small Storage are 192 more.
        assertEquals(1152, MinionYield.day(minion("Cobblestone"), new Setup(11).withChest(3), 24).items().get("COBBLESTONE"), 1e-6);
    }

    /** 38 whole ones of 160, and the 91.4 left over lie there as cobblestone. */
    @Test
    void aCompactorKeepsWholeOnesAndTheRestRaw() {
        var day = MinionYield.day(minion("Cobblestone"), compacted(11), 24);
        assertEquals(38, day.items().get("ENCHANTED_COBBLESTONE"), 1e-9);
        assertEquals(6171.43 - 38 * 160, day.items().get("COBBLESTONE"), 0.01);
    }

    /** With 1 slot 159 cobblestone never fit, so nothing is ever compacted. With 3 the first one is. */
    @Test
    void aCompactorNeedsRoomForWhatItCompacts() {
        assertEquals(64, MinionYield.room(new long[] {160}, 1));
        assertEquals(128, MinionYield.room(new long[] {160}, 2));
        assertEquals(160 + 128, MinionYield.room(new long[] {160}, 3));
        assertEquals(65 * 160 + 128, MinionYield.room(new long[] {160}, 4));
        // Six slots: one block, 129 enchanted in 3 slots and 128 raw in 2.
        assertEquals(25_600 + 129 * 160 + 128, MinionYield.room(new long[] {160, 160}, 6));
        var first = MinionYield.day(minion("Cobblestone"), compacted(1), 24);
        assertEquals(Map.of("COBBLESTONE", 64.0), first.items());
    }

    /** Speeds add up: 25% and 5% are 1.3 times as fast, and a Catalyst only triples the drops. */
    @Test
    void boostsAddUpAndACatalystMultiplies() {
        var plain = MinionYield.day(minion("Coal"), new Setup(5), 1);
        var fast = MinionYield.day(minion("Coal"), new Setup(5, MinionYield.LAVA, Set.of(MinionYield.EXPANDER), 0), 1);
        assertEquals(1.3, fast.harvests() / plain.harvests(), 1e-9);
        var tripled = MinionYield.day(minion("Coal"), new Setup(5, "CATALYST", Set.of(), 0), 1);
        assertEquals(plain.harvests(), tripled.harvests(), 1e-9);
        assertEquals(3, tripled.made().get("COAL") / plain.made().get("COAL"), 1e-9);
    }

    @Test
    void upgradesAddTheirOwnItems() {
        var slime = MinionYield.harvest(minion("Slime"), new Setup(5, "", Set.of(MinionYield.DIAMONDS, MinionYield.SOIL), 0), false);
        assertEquals(Map.of("SLIME_BALL", 2.0, "DIAMOND", 0.2, "SULPHUR_ORE", 1.0, "CORRUPTED_FRAGMENT", 1.0), slime);
        assertFalse(MinionYield.harvest(minion("Coal"), new Setup(5, "", Set.of(MinionYield.SOIL), 0), false).containsKey("SULPHUR_ORE"));
        assertEquals(Set.of("IRON_ORE"), MinionYield.harvest(minion("Iron"), compacted(5), false).keySet());
        assertEquals(Set.of("IRON_INGOT"), MinionYield.harvest(minion("Iron"), new Setup(5, "", Set.of(MinionYield.DWARVEN), 0), false).keySet());
    }

    /** String, eyes and iron share the one slot of Tier I: only the string gets it. Tier II has room for all three. */
    @Test
    void aSecondDropNeedsASlotOfItsOwn() {
        var full = MinionYield.day(minion("Tarantula"), new Setup(1), 24);
        assertEquals(Map.of("STRING", 64.0), full.items());
        assertEquals(3, MinionYield.day(minion("Tarantula"), new Setup(2), 24).items().size());
    }

    /** Every minion, three tiers, against what the wiki's own calculator says. The exceptions are listed with reasons. */
    @Test
    void theWikisCalculatorSaysTheSame() throws Exception {
        var npc = new HashMap<String, Double>();
        var rows = new ArrayList<String[]>();
        try (var in = new BufferedReader(new InputStreamReader(
                MinionYieldTest.class.getResourceAsStream("/minion_wiki_check.tsv"), StandardCharsets.UTF_8))) {
            for (String line; (line = in.readLine()) != null;) {
                String[] f = line.split("\t");
                if (f[0].equals("npc")) npc.put(f[1], Double.parseDouble(f[2]));
                else if (f[0].equals("minion")) rows.add(f);
            }
        }
        // It makes as many of these, and prices them wrong or by an older recipe: the amounts are checked below.
        var priced = Set.of("SPONGE_GENERATOR", "MELON_GENERATOR", "RED_SAND_GENERATOR", "COD_GENERATOR", "FLOWER_GENERATOR");
        var off = new ArrayList<String>();
        for (var row : rows) {
            if (priced.contains(row[1])) continue;
            var minion = MinionTable.names().stream().filter(m -> m.id().equals(row[1])).findFirst().orElseThrow();
            for (int i = 0; i < 3; i++) {
                int tier = new int[] {1, 5, 11}[i];
                double wiki = Double.parseDouble(row[2 + i]);
                var tools = new java.util.HashSet<String>(Set.of(MinionYield.COMPACTOR));
                MinionFacts.tool(minion.id()).ifPresent(tool -> tools.add(tool.upgrade()));
                MinionFacts.adds(minion.id()).ifPresent(more -> tools.add(more.upgrade()));
                var setup = new Setup(tier, "", tools, 0);
                double harvests = 86_400 / (2 * MinionYield.seconds(minion, setup));
                var made = new HashMap<String, Double>();
                MinionYield.harvest(minion, setup, true).forEach((item, n) -> made.put(item, n * harvests));
                double ours = new MinionYield.Day(Map.of(), made, harvests, 0).unlimited(true, id -> npc.getOrDefault(id, 0.0));
                if (Math.abs(ours / wiki - 1) > 0.003) off.add(row[1] + " " + tier + ": " + Math.round(ours) + " / " + Math.round(wiki));
            }
        }
        assertEquals(List.of(), off);
        assertTrue(rows.size() - priced.size() >= 60, "minions checked: " + rows.size());
        // 28 x 40 + 32 Sponge, 2,000 Melons of 9 slices, 10 x 160 + 62 Red Sand and 7 x 160 + 17 Raw Cod on its list.
        Map.of("Sponge", 1152, "Melon", 18_000, "Red Sand", 1662, "Cod", 1137).forEach((name, wiki) -> {
            var setup = new Setup(1);
            double made = 86_400 / (2 * MinionYield.seconds(minion(name), setup))
                    * MinionYield.harvest(minion(name), setup, true).values().iterator().next();
            assertEquals(wiki, made, 1, name);
        });
    }
}
