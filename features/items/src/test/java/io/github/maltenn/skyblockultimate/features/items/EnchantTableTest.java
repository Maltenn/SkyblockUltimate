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
