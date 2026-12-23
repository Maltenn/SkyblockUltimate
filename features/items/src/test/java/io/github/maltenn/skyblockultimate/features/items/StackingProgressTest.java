package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.EvolvingItemsTest.item;
import static io.github.maltenn.skyblockultimate.features.items.StackingProgress.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import org.junit.jupiter.api.Test;

class StackingProgressTest {
    static SkyblockItem tool(String uuid, String enchant, int level, String field, long count) {
        return item("""
                {"id":"DIVAN_DRILL","uuid":"%s","enchantments":{"%s":%s},"%s":%s}
                """.formatted(uuid, enchant, level, field, count));
    }

    @Test
    void targets() {
        var drill = read(tool("d", "compact", 7, "compact_blocks", 152004)).orElseThrow();
        assertEquals(8, drill.nextLevel().orElseThrow());
        assertEquals(500000, drill.nextTarget().orElseThrow());
        assertEquals(347996, drill.left().orElseThrow());
        assertEquals("blocks", drill.unit());
        var helmet = read(tool("h", "hecatomb", 4, "hecatomb_s_runs", 7)).orElseThrow();
        assertEquals(5, helmet.nextLevel().orElseThrow());
        assertEquals("S runs", helmet.unit());
        assertEquals(13, helmet.left().orElseThrow()); // Shared ladder has V at 20.
        assertTrue(read(tool("a", "compact", 10, "compact_blocks", 7)).orElseThrow().left().isEmpty());
        assertTrue(read(tool("a", "compact", 1, "compact_blocks", 1000000)).orElseThrow().nextLevel().isEmpty());
        assertTrue(read(tool("a", "sharpness", 1, "compact_blocks", 7)).isEmpty());
    }

    @Test
    void fields() {
        assertEquals("kills", read(tool("a", "expertise", 1, "expertise_kills", 7)).orElseThrow().unit());
        assertEquals("Combat XP", read(tool("a", "champion", 1, "champion_combat_xp", 7)).orElseThrow().unit());
        assertEquals("Combat XP", read(tool("a", "toxophilite", 1, "toxophilite_combat_xp", 7)).orElseThrow().unit());
        assertEquals("logs", read(tool("a", "absorb", 1, "absorb_logs_chopped", 7)).orElseThrow().unit());
        assertEquals("crops", read(tool("a", "cultivating", 1, "farmed_cultivating", 7)).orElseThrow().unit());
    }

    @Test
    void lore() {
        String compact = """
                {"id":"DRILL","enchantments":{"compact":7}}
                """;
        var exact = read(item(compact, "Compact VII 152,004")).orElseThrow();
        assertEquals(152004, exact.count());
        assertFalse(exact.approximate());
        assertTrue(read(item(compact, "Compact VII")).isEmpty());
        var rounded = read(item("""
                {"id":"BOW","enchantments":{"toxophilite":8}}
                """, "Toxophilite VIII 2.1M")).orElseThrow();
        assertEquals(2100000, rounded.count());
        assertTrue(rounded.approximate());
    }

    @Test
    void durations() {
        assertEquals("<1m", duration(30));
        assertEquals("45m", duration(2700));
        assertEquals("3h 10m", duration(11400));
        assertEquals("2d 4h", duration(187200));
        assertEquals(">30d", duration(31 * 86400));
    }
}
