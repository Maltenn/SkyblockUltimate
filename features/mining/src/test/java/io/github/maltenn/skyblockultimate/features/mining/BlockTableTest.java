package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class BlockTableTest {
    @Test
    void sourcesAndRanges() {
        // Everything else is named by the block data of the NotEnoughUpdates item data repository.
        var guesses = Set.of("Netherrack", "Stone", "Cobblestone", "End Stone", "Obsidian");
        for (var row : BlockTable.ROWS) {
            assertTrue(row.vanillaId().startsWith("minecraft:"));
            assertTrue(row.strength() > 0);
            assertTrue(row.breakingPower() >= 1 && row.breakingPower() <= 10);
            if (guesses.contains(row.name()) || row.vanillaId().endsWith("_ore")
                    || row.vanillaId().startsWith("minecraft:raw_")) {
                assertEquals(BlockTable.Confidence.UNVERIFIED, row.confidence());
            } else if (row.gem().isEmpty() && !row.islands().equals(Set.of("mining_3"))) {
                assertEquals(BlockTable.Confidence.DOCS, row.confidence());
            }
            assertEquals(switch (row.category()) {
                case STONE, ORE, OTHER -> false;
                default -> true;
            }, row.instantDerived());
            assertTrue(BlockTable.lookup(row.vanillaId(), "hub", "").isEmpty());
        }
    }

    @Test
    void gemstonesSincePatch0273() {
        var strengths = java.util.Map.of("red", 2500L, "orange", 3000L, "yellow", 3500L, "magenta", 4000L,
                "white", 3000L, "black", 4000L, "blue", 4000L, "brown", 4000L, "green", 4000L);
        strengths.forEach((colour, strength) -> assertEquals(strength, BlockTable.lookup(
                "minecraft:" + colour + "_stained_glass", "mineshaft", "").orElseThrow().strength(), colour));
    }

    /** The ores of patch 0.28. Source: Skyblocker PickobulusHelper.java. */
    @Test
    void newOresOfTheEarlyMines() {
        for (String island : new String[]{"mining_1", "mining_2"}) {
            assertEquals("Copper Ore", name("copper_ore", island, ""));
            assertEquals("Pure Copper", name("raw_copper_block", island, ""));
            assertEquals("Pure Iron", name("raw_iron_block", island, ""));
            assertEquals("Pure Gold", name("raw_gold_block", island, ""));
        }
        assertEquals(2, BlockTable.lookup("minecraft:raw_copper_block", "mining_2", "").orElseThrow().breakingPower());
        assertEquals(3, BlockTable.lookup("minecraft:raw_gold_block", "mining_2", "").orElseThrow().breakingPower());
        assertTrue(BlockTable.lookup("minecraft:raw_iron_block", "crystal_hollows", "").isEmpty());
    }

    @Test
    void locationDecides() {
        assertEquals("Hard Stone", name("stone", "crystal_hollows", ""));
        assertEquals("Stone", name("stone", "mining_1", ""));
        assertEquals("Cobblestone", name("cobblestone", "mining_3", "Forge"));
        assertEquals("Tungsten", name("cobblestone", "mining_3", "Glacite Tunnels"));
        assertEquals("Tungsten", name("cobblestone", "mining_3", "Great Glacite Lake"));
        assertEquals("Tungsten", name("cobblestone", "mineshaft", ""));
        assertEquals("Umber", name("terracotta", "mineshaft", ""));
        assertTrue(BlockTable.lookup("minecraft:terracotta", "mining_3", "Forge").isEmpty());
        assertTrue(BlockTable.lookup("minecraft:diamond_block", "mining_2", "").isEmpty());
        assertTrue(BlockTable.lookup("minecraft:stone", "combat_3", "").isEmpty());
    }

    @Test
    void greyBlocksAreMithrilInTheDwarvenMinesAndRockInTheHollows() {
        for (String id : new String[]{"gray_wool", "cyan_terracotta"}) {
            assertEquals("Hard Stone", name(id, "crystal_hollows", ""));
            assertEquals("Gray Mithril", name(id, "mining_3", ""));
            assertEquals("Gray Mithril", name(id, "mineshaft", ""));
        }
        assertEquals(100, BlockTable.lookup("minecraft:cyan_terracotta", "crystal_hollows", "").orElseThrow().strength());
        assertEquals(50, BlockTable.lookup("minecraft:stone", "crystal_hollows", "").orElseThrow().strength());
        assertEquals("Hard Stone", name("brown_terracotta", "crystal_hollows", ""));
        assertEquals("Umber", name("brown_terracotta", "mineshaft", ""));
        assertEquals("Umber", name("red_sandstone", "mining_3", "Glacite Tunnels"));
        assertEquals("Hard Stone", name("light_gray_wool", "mineshaft", ""));
        assertEquals("Pure Gold", name("gold_block", "mineshaft", ""));
        assertEquals("Pure Coal", name("coal_block", "crystal_hollows", ""));
        assertEquals("Ender Node", name("purple_terracotta", "combat_3", ""));
        assertEquals("Sulphur", name("sponge", "crimson_isle", ""));
        assertTrue(BlockTable.lookup("minecraft:polished_diorite", "crystal_hollows", "").isEmpty());
    }

    @Test
    void aGemWhereNoSourceNamesItIsAnEstimate() {
        assertEquals(BlockTable.Confidence.DOCS, gem("lime", "crystal_hollows"));
        assertEquals(BlockTable.Confidence.DOCS, gem("white", "crimson_isle"));
        assertEquals(BlockTable.Confidence.UNVERIFIED, gem("white", "crystal_hollows"));
        assertEquals(BlockTable.Confidence.UNVERIFIED, gem("black", "crystal_hollows"));
    }

    private BlockTable.Confidence gem(String colour, String island) {
        return BlockTable.lookup("minecraft:" + colour + "_stained_glass", island, "").orElseThrow().confidence();
    }

    private String name(String id, String island, String area) {
        return BlockTable.lookup("minecraft:" + id, island, area).orElseThrow().name();
    }

    @Test
    void gemstoneStrengths() {
        var strengths = Map.of(Gem.Type.RUBY, 2500L, Gem.Type.TOPAZ, 3500L, Gem.Type.JASPER, 4000L, Gem.Type.ONYX, 4000L,
                Gem.Type.AQUAMARINE, 4000L, Gem.Type.CITRINE, 4000L, Gem.Type.PERIDOT, 4000L);
        for (var row : BlockTable.ROWS) {
            row.gem().ifPresent(gem -> assertEquals(strengths.getOrDefault(gem, 3000L), row.strength(), row.name()));
        }
    }

    @Test
    void coloursInGemEnumOrder() {
        String[] colours = {"red", "purple", "lime", "light_blue", "orange", "yellow", "magenta", "white",
                "black", "blue", "brown", "green"};
        for (var gem : Gem.Type.values()) {
            for (String suffix : new String[]{"_stained_glass", "_stained_glass_pane"}) {
                var id = "minecraft:" + colours[gem.ordinal()] + suffix;
                assertEquals(gem, BlockTable.lookup(id, "crystal_hollows", "").orElseThrow().gem().orElseThrow());
            }
        }
    }
}
