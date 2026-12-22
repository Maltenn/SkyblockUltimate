package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.api.item.Rarity.*;
import static io.github.maltenn.skyblockultimate.features.world.DianaRateInputs.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class DianaRateInputsTest {
    @Test
    void latestChangeAndOverrides() {
        var menu = Reading.UNKNOWN.update(17.5, 10, "menu");
        var tab = menu.update(30, 20, "tab");
        assertSame(tab, tab.update(10, 15, "menu"));
        assertSame(tab, tab.update(30, 25, "menu"));
        assertEquals("menu", tab.update(45, 30, "menu").source());
        var auto = choose(tab, menu, 566L, MYTHIC, EPIC, -1, 15, -1, "auto");
        assertEquals(45, auto.tracking());
        assertEquals("tab", auto.source());
        assertEquals(566, auto.mf());
        assertEquals("last drop", auto.mfSource());
        assertEquals(MYTHIC, auto.griffin());
        var set = choose(tab, menu, 566L, MYTHIC, null, 0, 2.5, 0, "legendary");
        assertEquals(2.5, set.tracking());
        assertEquals(0, set.mf());
        assertEquals(LEGENDARY, set.griffin());
        assertEquals("set", set.griffinSource());
        assertEquals("set", set.source());
        assertEquals("set", set.mfSource());
    }

    @Test
    void petAndFallbacks() {
        assertEquals(MYTHIC, active(null, "[Lvl 100] Griffin", "Mythic").orElseThrow());
        assertEquals(EPIC, active("epic", "Griffin", "Mythic").orElseThrow());
        var swapped = active(null, "Rabbit", "common");
        var saved = choose(Reading.UNKNOWN, new Reading(68.9, 1, "menu"), null,
                swapped.orElse(null), MYTHIC, -1, 0, -1, "auto");
        assertEquals(MYTHIC, saved.griffin());
        assertEquals("menu, general", saved.mfSource());
        var empty = choose(Reading.UNKNOWN, Reading.UNKNOWN, null, null, null, -1, 0, -1, "auto");
        assertEquals(LEGENDARY, empty.griffin());
        assertEquals("assumed", empty.griffinSource());
        assertEquals(0, empty.tracking());
        assertEquals(0, empty.mf());
        assertEquals("not read", empty.source());
        assertEquals("not read", empty.mfSource());
    }
}
