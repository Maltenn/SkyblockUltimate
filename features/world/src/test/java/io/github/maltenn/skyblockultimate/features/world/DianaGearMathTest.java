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

    /** At 500 Magic Find more of it does nothing, Tracking still does. */
    @Test void nothingAboveTheCap() {
        var full = new DianaGearMath(505d, 0d, Rarity.MYTHIC);
        assertEquals(0, full.gain(0d, 0d, 20d, 0d).orElseThrow());
        assertTrue(full.gain(0d, 0d, 0d, 15d).orElseThrow() > .1);
        assertEquals(600 / 590d - 1,
                new DianaGearMath(490d, 0d, Rarity.MYTHIC).gain(0d, 0d, 20d, 0d).orElseThrow(), 1e-9);
    }

    /** Its lore, in NotEnoughUpdates-REPO: +1 Magic Find per digit of the coins it ate. */
    @Test void avariceGivesMagicFindPerDigit() {
        var fact = DianaGearTable.DATA.get("CROWN_OF_AVARICE").getFirst();
        assertEquals(1, fact.amount());
        assertEquals("digit", fact.per());
    }

    /** King of Kings is the same on both: up to +10 at level 100 (diana.md, NotEnoughUpdates-REPO petnums.json). */
    @Test void legendaryAndMythicGriffinGiveTheSameMagicFind() {
        assertEquals(10, DianaGearTable.amount("GRIFFIN;4", "mf") * 100, 1e-9);
        assertEquals(DianaGearTable.amount("GRIFFIN;5", "mf"), DianaGearTable.amount("GRIFFIN;4", "mf"));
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
