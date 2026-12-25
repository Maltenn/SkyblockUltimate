package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class BlockTableTest {
    @Test
    void sourcesAndRanges() {
        var docs = Set.of("gray_wool", "cyan_terracotta", "prismarine", "prismarine_bricks",
                "dark_prismarine", "light_blue_wool", "packed_ice");
        for (var row : BlockTable.ROWS) {
            assertTrue(row.vanillaId().startsWith("minecraft:"));
            assertTrue(row.strength() > 0);
            assertTrue(row.breakingPower() >= 1 && row.breakingPower() <= 10);
            assertEquals(docs.contains(row.vanillaId().substring(10)), row.confidence() == BlockTable.Confidence.DOCS);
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
