package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.*;
import org.junit.jupiter.api.Test;

class DianaCrownReadingTest {
    static final String CROWN = "CROWN_OF_AVARICE";

    static SkyblockItem item(String id, String uuid, Number coins, String... lore) {
        return new SkyblockItem(id, Optional.ofNullable(uuid), id, List.of(lore), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(),
                coins == null ? Map.of() : Map.of("collected_coins", coins));
    }

    @Test
    void exactIdsAndAttributePriority() {
        for (Number n : List.<Number>of(35, 35L)) {
            var reading = DianaCrownReading.read(item(CROWN, null, n, "Coins Consumed: 99")).orElseThrow();
            assertEquals(35, reading.coins());
            assertEquals("", reading.uuid());
            assertEquals(DianaCrownReading.Source.ATTRIBUTE, reading.source());
        }
        assertEquals(1_000_000_000L, DianaCrownReading.read(item(CROWN + "_CELEBRATION", "a",
                3_000_000_000L)).orElseThrow().coins());
        for (String id : List.of(CROWN + "_ROYAL", "CROWN_OF_GREED", "GOLD_HELMET"))
            assertTrue(DianaCrownReading.read(item(id, "a", 1, "Coins Consumed: 100")).isEmpty());
    }

    @Test
    void fallbackAndFirstBonusAfterCounter() {
        var reading = DianaCrownReading.read(item(CROWN, "a", null, "+5 Magic Find", " Coins Consumed: 482,113,950 ",
                "Grants +2.5 Magic Find against", "  +25\uE01A Magic Find \uE07E", "+9✯ Magic Find")).orElseThrow();
        assertEquals(DianaCrownReading.Source.LORE, reading.source());
        assertEquals(482_113_950L, reading.coins());
        assertEquals(25, reading.magicFind().orElseThrow());
        assertTrue(DianaCrownReading.read(item(CROWN, "a", 1, "+5 Magic Find", "Coins Consumed: 1"))
                .orElseThrow().magicFind().isEmpty());
        assertEquals(2.5, DianaCrownReading.read(item(CROWN, "a", null, "Coins Consumed: 1",
                "  +2.5 Magic Find ")).orElseThrow().magicFind().orElseThrow());
    }

    @Test
    void missingOrInvalid() {
        assertTrue(DianaCrownReading.read(item(CROWN, "a", null)).isEmpty());
        for (var line : List.of("(Perk changes at 1B Coins consumed)", "Coins Consumed: 1.2M", "Coins Consumed: 48,11"))
            assertFalse(DianaCrownPatterns.COINS.compiled().matcher(line).matches());
        assertFalse(DianaCrownPatterns.MAGIC_FIND.compiled().matcher("Grants +2.5 Magic Find against").matches());
    }
}
