package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import java.util.*;
import org.junit.jupiter.api.Test;

class DianaGearMathTest {
    @Test void ratios() {
        var math = new DianaGearMath(300d, 30d, Rarity.MYTHIC);
        assertEquals(.0125, math.gain(5d, 0d, 10d, 0d, .001).orElseThrow(), 1e-8);
        assertEquals(.110, math.gain(0d, 0d, 0d, 15d, .001).orElseThrow(), .001);
        assertEquals(0, math.gain(0d, 0d, 0d, 0d, .001).orElseThrow());
        assertEquals(0, math.gain(0d, 0d, 5d, 0d, .25).orElseThrow());
        assertTrue(math.gain(null, 0d, 5d, 0d, .001).isEmpty());
    }

    /** Its lore, in NotEnoughUpdates-REPO: +1 Magic Find per digit of the coins it ate. */
    @Test void avariceGivesMagicFindPerDigit() {
        var fact = DianaGearTable.DATA.get("CROWN_OF_AVARICE").getFirst();
        assertEquals(1, fact.amount());
        assertEquals("digit", fact.per());
    }

    @Test void sourcedTable() {
        var keys = new HashSet<String>();
        for (var rows : DianaGearTable.DATA.values()) for (var row : rows) {
            assertTrue(Set.of("helmet", "cloak", "weapon", "item", "pet", "book", "attribute",
                    "perk", "spade").contains(row.slot()));
            assertTrue(keys.add(row.id() + ":" + row.stat()));
            assertFalse(row.source().isBlank());
        }
    }
}
