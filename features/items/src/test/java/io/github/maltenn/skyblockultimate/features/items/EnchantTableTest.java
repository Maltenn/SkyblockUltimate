package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.items.EnchantTable.Grade;
import java.util.*;
import org.junit.jupiter.api.Test;

class EnchantTableTest {
    @Test
    void gradesAndExceptions() {
        var none = OptionalInt.empty();
        assertEquals(List.of(Grade.LOW, Grade.TABLE, Grade.HIGH, Grade.MAX, Grade.MAX),
                List.of(4, 5, 6, 7, 8).stream().map(n -> EnchantTable.classify("sharpness", n, "", none)).toList());
        assertEquals(Grade.MAX, EnchantTable.classify("silk_touch", 1, "", none));
        assertEquals(Grade.TABLE, EnchantTable.classify("compact", 1, "", none));
        assertEquals(Grade.MAX, EnchantTable.classify("compact", 10, "", none));
        assertEquals(Grade.ULTIMATE, EnchantTable.classify("ultimate_wise", 99, "", none));
        assertEquals(1, EnchantTable.rule("ultimate_one_for_all", "", none).orElseThrow().max());
        assertEquals(Grade.MAX, EnchantTable.classify("efficiency", 5, "SWORD", none));
        assertEquals(Grade.TABLE, EnchantTable.classify("efficiency", 5, "DUNGEON PICKAXE", none));
    }

    /** Cultivating since spring 2026, Absorb since 0.27.1. Both were 300k, 1.5M and 5M in the middle before. */
    @Test
    void stackingGoalsOfToday() {
        var today = List.of(1_000, 5_000, 25_000, 100_000, 250_000, 1_000_000, 2_500_000, 10_000_000, 25_000_000);
        assertEquals(today, EnchantTable.MILESTONES.get("cultivating"));
        assertEquals(today, EnchantTable.MILESTONES.get("absorb"));
        assertEquals(1_000_000, EnchantTable.MILESTONES.get("compact").getLast());
        EnchantTable.MILESTONES.forEach((id, goals) -> {
            assertEquals(9, goals.size(), id);
            assertEquals(goals.stream().sorted().distinct().toList(), goals, id);
        });
    }

    /** Taken out of the game: Sunder in 0.24.3, Smelting Touch in 0.28. */
    @Test
    void removedEnchantmentsHaveNoLevels() {
        for (String id : List.of("sunder", "smelting_touch"))
            assertEquals(Grade.UNKNOWN, EnchantTable.classify(id, 1, "", OptionalInt.empty()), id);
    }

    @Test
    void todaysKeysHaveTheirCaps() {
        var none = OptionalInt.empty();
        assertEquals(Grade.MAX, EnchantTable.classify("looting_new", 7, "", none));
        assertEquals(Grade.HIGH, EnchantTable.classify("looting_new", 6, "", none));
        assertEquals(Grade.MAX, EnchantTable.classify("PROSECUTE", 6, "", none));
        assertEquals("Loo", EnchantShort.of("looting_new"));
        assertEquals("Psc", EnchantShort.of("PROSECUTE"));
    }

    @Test
    void bazaarOnlyRaisesKnownCaps() {
        assertEquals(Grade.HIGH, EnchantTable.classify("sharpness", 7, "", OptionalInt.of(8)));
        assertEquals(Grade.TABLE, EnchantTable.classify("sharpness", 5, "", OptionalInt.of(4)));
        assertEquals(Grade.UNKNOWN, EnchantTable.classify("new", 4, "", OptionalInt.empty()));
        var rule = EnchantTable.rule("new", "", OptionalInt.of(4)).orElseThrow();
        assertEquals("bazaar", rule.confidence());
        assertEquals(Grade.MAX, rule.grade(4));
    }
}
