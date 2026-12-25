package io.github.maltenn.skyblockultimate.api.setting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class ScopedRowsTest {
    @Test
    void anIslandWithoutItsOwnListFollowsEverywhere() {
        String saved = "hide bits\norder a b";
        assertFalse(ScopedRows.has(saved, "garden"));
        assertEquals(saved, ScopedRows.rows(saved, "garden"));
        assertEquals(saved, ScopedRows.rows(saved, ""));
        assertEquals("", ScopedRows.rows("", "garden"));
    }

    @Test
    void anIslandsOwnListReplacesTheOneForEverywhereThere() {
        String saved = ScopedRows.with("hide bits", "garden", "hide copper\norder a b");
        assertEquals("hide bits\nat garden only\nat garden hide copper\nat garden order a b", saved);
        assertTrue(ScopedRows.has(saved, "garden"));
        assertEquals("hide copper\norder a b", ScopedRows.rows(saved, "garden"));
        assertEquals("hide bits", ScopedRows.rows(saved, "hub"));
        assertEquals("hide bits", ScopedRows.own(saved, ""));
        assertEquals(List.of("garden"), ScopedRows.scopes(saved));
    }

    @Test
    void anOwnListThatChangesNothingStillCounts() {
        String saved = ScopedRows.with("hide bits", "dungeon", "");
        assertTrue(ScopedRows.has(saved, "dungeon"));
        assertEquals("", ScopedRows.rows(saved, "dungeon"));
        assertEquals("hide bits", ScopedRows.without(saved, "dungeon"));
    }

    @Test
    void savingOneListKeepsTheOthers() {
        String saved = ScopedRows.with(ScopedRows.with("hide bits", "garden", "hide copper"), "dungeon", "hide keys");
        saved = ScopedRows.with(saved, "", "hide purse");
        assertEquals("hide purse", ScopedRows.own(saved, ""));
        assertEquals("hide copper", ScopedRows.own(saved, "garden"));
        saved = ScopedRows.with(saved, "garden", "hide sowdust");
        assertEquals("hide sowdust", ScopedRows.own(saved, "garden"));
        assertEquals("hide keys", ScopedRows.own(saved, "dungeon"));
        assertEquals("hide purse", ScopedRows.own(saved, ""));
        assertEquals(List.of("dungeon", "garden"), ScopedRows.scopes(saved));
    }

    @Test
    void oneIslandsNameInsideAnotherIsNotMixedUp() {
        String saved = ScopedRows.with(ScopedRows.with("", "dungeon", "hide a"), "dungeon_hub", "hide b");
        assertEquals("hide a", ScopedRows.own(saved, "dungeon"));
        assertEquals("hide b", ScopedRows.own(saved, "dungeon_hub"));
        assertEquals("at dungeon_hub only\nat dungeon_hub hide b", ScopedRows.without(saved, "dungeon"));
    }

    @Test
    void aRowForEverywhereCannotClaimAnIsland() {
        assertEquals("hide bits", ScopedRows.with("", "", "hide bits\nat garden hide copper"));
        assertThrows(IllegalArgumentException.class, () -> ScopedRows.with("", "The Garden", "hide bits"));
    }
}
