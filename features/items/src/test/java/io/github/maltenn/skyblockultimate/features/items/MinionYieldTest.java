package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.items.MinionTable.Minion;
import io.github.maltenn.skyblockultimate.features.items.MinionYield.Setup;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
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
        var slime = MinionYield.harvest(minion("Slime"), new Setup(5, "", Set.of(MinionYield.DIAMONDS, MinionYield.SOIL), 0));
        assertEquals(Map.of("SLIME_BALL", 1.8, "DIAMOND", 0.1 * 1.8, "SULPHUR_ORE", 1.0, "CORRUPTED_FRAGMENT", 1.0), slime);
        assertFalse(MinionYield.harvest(minion("Coal"), new Setup(5, "", Set.of(MinionYield.SOIL), 0)).containsKey("SULPHUR_ORE"));
        assertEquals(Set.of("IRON_ORE"), MinionYield.harvest(minion("Iron"), compacted(5)).keySet());
        assertEquals(Set.of("IRON_INGOT"), MinionYield.harvest(minion("Iron"), new Setup(5, "", Set.of(MinionYield.DWARVEN), 0)).keySet());
    }

    /** String, eyes and iron share the one slot of Tier I: only the string gets it. Tier II has room for all three. */
    @Test
    void aSecondDropNeedsASlotOfItsOwn() {
        var full = MinionYield.day(minion("Tarantula"), new Setup(1), 24);
        assertEquals(Map.of("STRING", 64.0), full.items());
        assertEquals(3, MinionYield.day(minion("Tarantula"), new Setup(2), 24).items().size());
    }

    /** Raw items of a day without a limit: 86,400 s over two actions, times what one harvest drops. */
    private static double made(String name, int tier, String item) {
        return MinionYield.day(minion(name), new Setup(tier), 24).made().get(item);
    }

    /** The seconds are printed on the minion items, the drops are what a block or mob drops. All worked out by hand. */
    @Test
    void secondsAndDropsMakeADay() {
        // 14 s at I are 3,085.71 harvests, 7 s at XI are 6,171.43.
        assertEquals(3085.71, made("Cobblestone", 1, "COBBLESTONE"), 0.01);
        assertEquals(6171.43, made("Cobblestone", 11, "COBBLESTONE"), 0.01);
        // A block of clay is 4 balls: 16 s, 2,700 harvests.
        assertEquals(10_800, made("Clay", 11, "CLAY_BALL"), 0.01);
        // 3 logs a tree while away: 48 s, 900 harvests.
        assertEquals(2700, made("Oak", 1, "LOG"), 0.01);
        // 22 s, 1,963.64 harvests of 1.8.
        assertEquals(3534.55, made("Slime", 5, "SLIME_BALL"), 0.01);
        // 13 s, 3,323.08 zombies: flesh from each, a poisonous potato from 5%, a carrot from 2.5%.
        assertEquals(3323.08, made("Zombie", 11, "ROTTEN_FLESH"), 0.01);
        assertEquals(166.15, made("Zombie", 11, "POISONOUS_POTATO"), 0.01);
        assertEquals(83.08, made("Zombie", 11, "CARROT_ITEM"), 0.01);
        assertEquals(2326.15, made("Rabbit", 11, "RABBIT_FOOT"), 0.01);
        // 10 s, 4,320 harvests.
        assertEquals(13_651.2, made("Tarantula", 11, "STRING"), 0.01);
        assertEquals(864, made("Tarantula", 11, "IRON_INGOT"), 0.01);
        // Ore drops 4 to 5 redstone, 4 to 8 lapis, melons 3 to 7 slices.
        assertEquals(4.5, minion("Redstone").harvest());
        assertEquals(6, minion("Lapis").harvest());
        assertEquals(5, minion("Melon").harvest());
    }

    /** Every minion is on the list, or the page says that nobody knows. The two that left the game's crafts have other places. */
    @Test
    void nothingIsLeftOutSilently() {
        var silent = MinionTable.names().stream().filter(m -> MinionFacts.drops(m.id()).isEmpty() && !MinionFacts.unknown(m.id()))
                .map(Minion::name).sorted().toList();
        assertEquals(List.of("Fishing Minion", "Inferno Minion"), silent);
        for (String name : List.of("Sven", "Copper")) {
            assertTrue(MinionFacts.unknown(minion(name).id()));
            assertEquals("", minion(name).product());
            assertEquals(Map.of(), MinionYield.day(minion(name), new Setup(5), 24).items());
        }
    }

    /** What a wiki under a non-commercial licence says never gets back in. */
    @Test
    void everyDropNamesAUsableSource() throws Exception {
        try (var in = new BufferedReader(new InputStreamReader(
                MinionFacts.class.getResourceAsStream("/data/items/minion_facts.tsv"), StandardCharsets.UTF_8))) {
            for (String line; (line = in.readLine()) != null;) {
                if (line.startsWith("#")) continue;
                String source = line.substring(line.lastIndexOf('\t') + 1);
                assertTrue(source.contains("NEU ") || source.contains("Minecraft: ") || source.contains("Fandom ")
                        || source.contains("Hypixel") || line.startsWith("unknown\t"), line);
                assertFalse(source.matches(".*(MC |Minecraft Wiki|minecraft\\.wiki).*"), line);
                // A single fact of a wiki says so on the page.
                if (line.startsWith("drop\t") && source.contains("Fandom ") && !source.startsWith("Minecraft: ")) {
                    assertFalse(line.split("\t")[4].isEmpty(), line);
                }
            }
        }
    }
}
