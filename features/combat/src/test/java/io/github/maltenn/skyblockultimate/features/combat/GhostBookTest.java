package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.GhostBook.*;
import static io.github.maltenn.skyblockultimate.features.combat.GhostBook.Bestiary;
import static io.github.maltenn.skyblockultimate.features.combat.GhostBook.Source.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class GhostBookTest {
    @Test
    void bestiary() {
        var b = read(List.of("Zombie 21: 29,600/40,000", "Ghost 21: 29,614/40,000")).orElseThrow();
        assertEquals(new Bestiary("21", OptionalLong.of(29614), false), b);
        assertEquals(0, bestiaryKills(b, OptionalLong.empty()));
        assertEquals(7, bestiaryKills(b, OptionalLong.of(29607)));
        assertEquals(50, bestiaryKills(b, OptionalLong.of(29564)));
        assertEquals(0, bestiaryKills(b, OptionalLong.of(29563)));
        assertEquals(0, bestiaryKills(b, OptionalLong.of(29615)));
        assertEquals(0, bestiaryKills(b, b.kills()));
        var max = read(List.of("Ghost XXV: MAX")).orElseThrow();
        assertEquals(new Bestiary("XXV", OptionalLong.empty(), true), max);
        assertEquals(0, bestiaryKills(max, b.kills()));
    }

    @Test
    void sources() {
        assertEquals(BESTIARY, source("auto", recent(60010, 10), false));
        assertEquals(XP, source("auto", recent(60011, 10), false));
        assertEquals(XP, source("auto", true, true));
        assertEquals(NONE, source("bestiary", false, false));
        assertEquals(BESTIARY, source("bestiary", true, true));
        assertEquals(BESTIARY, source("bestiary", true, false));
        assertEquals(XP, source("xp", true, true));
        assertEquals(XP, source("xp", true, false));
        assertEquals(XP, source("xp", false, false));
    }

    @Test
    void limits() {
        assertFalse(mobCoins(1, false, 15000));
        assertTrue(mobCoins(2, false, 15000));
        assertTrue(mobCoins(15000, false, 15000));
        assertFalse(mobCoins(15001, false, 15000));
        assertFalse(mobCoins(2, true, 15000));
        assertTrue(combatXp("Combat", 150));
        assertTrue(combatXp("Combat", 10000));
        assertFalse(combatXp("Combat", 10001));
        assertFalse(combatXp("Combat", 0));
        assertFalse(combatXp("Mining", 150));
    }

    @Test
    void summaries() {
        assertEquals("Sorrow 2 · Plasma 5 · Volta 9 · Ghostly Boots 1",
                drops(Map.of("Volta", 9L, "Sorrow", 2L, "Ghostly Boots", 1L, "Plasma", 5L)));
        assertEquals("", drops(Map.of("Sorrow", 0L)));
    }
}
