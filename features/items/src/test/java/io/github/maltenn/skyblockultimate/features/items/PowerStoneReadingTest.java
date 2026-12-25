package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.PowerStoneReading.*;
import static io.github.maltenn.skyblockultimate.features.items.SetBookTest.item;
import static io.github.maltenn.skyblockultimate.features.items.TuningReadingTest.maxwell;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class PowerStoneReadingTest {
    static Menu powers() {
        return maxwell(item(10, "Bloody", "Starter Power", "You have: 1,263 Magical Power", "+34❁ Strength",
                        "Stats:", "+16 Strength", "+3.35 ❤ Health", "", "+20 Defense",
                        "Unique Power Bonus:", "+4.35% ☣ Crit Chance", "Other", "+19 Speed", "Power is selected!"),
                item(11, "Strong", "Stats:", "+30❁ Strength", "Unique Power Bonus:", "+2 Strength",
                        "Click to select power!"),
                item(12, "Locked", "Master Power"), item(13, "Stats Tuning", "+34❁ Strength"),
                item(14, "Close"), item(15, "Accessories Breakdown"), item(16, " "));
    }

    static Menu guide(String prefix, MenuItem... entries) {
        return new Menu("unknown", prefix + "Power Stones Guide", Optional.empty(), 54, List.of(entries));
    }

    static MenuItem entry(int slot, String power, String stone, boolean learned) {
        return item(slot, power, "Power stone:", "", stone, "Combat level required: XXV",
                learned ? "Learned: Yes ✔" : "Learned: Not Yet ✖");
    }

    @Test void blocksAndButtons() {
        var r = read(powers()).orElseThrow();
        assertEquals(1263, r.readMp().orElseThrow());
        assertEquals(3, r.powers().size());
        var p = r.powers().getFirst();
        assertEquals("Starter", p.tier().orElseThrow());
        assertFalse(p.selectable());
        assertFalse(p.locked());
        assertEquals(Set.of("strength", "health"), p.stats().keySet());
        assertEquals(16, p.stats().get("strength").amount());
        assertEquals(Set.of("crit_chance"), p.unique().keySet());
        assertTrue(r.powers().get(1).selectable());
        assertTrue(r.powers().getLast().locked());
    }

    @Test void stonePowersAndNegativeStats() {
        var r = read(maxwell(item(10, "Vitamin Life", "Grandiose Stone Power", "Stats:", "-324\uE010 Health",
                "+100\uE008 Defense"), item(11, "Bloody", "Master Stone Power"))).orElseThrow();
        assertEquals(2, r.powers().size());
        assertEquals("Grandiose", r.powers().getFirst().tier().orElseThrow());
        assertEquals(-324, r.powers().getFirst().stats().get("health").amount());
        assertEquals(100, r.powers().getFirst().stats().get("defense").amount());
        assertTrue(r.powers().getLast().locked());
    }

    @Test void guidePages() {
        for (String prefix : List.of("", "(1/2) ")) {
            var entries = read(guide(prefix, entry(1, "A", "9x Fang", true), entry(2, "B", "Rock", false),
                    entry(3, "C", "x9 Pearl", false))).orElseThrow().entries();
            assertTrue(entries.getFirst().learned());
            assertEquals("Fang", entries.getFirst().stone().orElseThrow());
            assertFalse(entries.get(1).learned());
            assertEquals("Rock", entries.get(1).stone().orElseThrow());
            assertEquals("XXV", entries.get(1).combat().orElseThrow());
            assertEquals("Pearl", entries.getLast().stone().orElseThrow());
        }
        assertTrue(read(TuningReadingTest.stats()).isEmpty());
    }
}
