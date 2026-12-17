package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class WatchListTest {
    @Test
    void documentedExample() {
        var list = WatchList.parse("Enchanted Carrot +10k; ENCHANTED_DIAMOND =1.5k; Cropie quiet +5; *Gemstone <20k/h");
        assertEquals(0, list.errors());
        var entries = list.entries();
        assertEquals(4, entries.size());
        assertEquals(10000, entries.getFirst().every().orElseThrow());
        assertEquals(1500, entries.get(1).total().orElseThrow());
        assertTrue(entries.get(2).quiet());
        assertEquals(5, entries.get(2).every().orElseThrow());
        assertTrue(entries.getLast().wildcard());
        assertEquals(20000, entries.getLast().floorPerHour().orElseThrow());
        assertTrue(WatchList.matches(entries.getLast(), "", "Rough Ruby Gemstone"));
    }

    @Test
    void separatorsAmountsAndRecovery() {
        var list = WatchList.parse("Coal +1,000, Iron =1.2M <.5k/h +2b quiet; coal +3; Tin +0 =2 <3; Ore +0.0001k");
        assertEquals(4, list.entries().size());
        assertEquals(4, list.errors());
        assertEquals("Coal", list.entries().getFirst().query());
        assertEquals(1000, list.entries().getFirst().every().orElseThrow());
        var iron = list.entries().get(1);
        assertEquals(1200000, iron.total().orElseThrow());
        assertEquals(2000000000, iron.every().orElseThrow());
        assertTrue(iron.quiet());
        assertEquals(2, list.entries().get(2).total().orElseThrow());
        assertEquals(16, WatchList.parse(IntStream.range(0, 20).mapToObj(i -> "Item " + i)
                .collect(Collectors.joining(";"))).entries().size());
    }

    @Test
    void anchoredAndMostSpecificFirst() {
        var list = WatchList.parse("Enchanted *; Coal; enchanted_coal; Enchanted Coal");
        assertFalse(WatchList.matches(list.entries().get(1), "", "Enchanted Coal"));
        assertEquals("enchanted_coal", list.resolve("ENCHANTED_COAL", "Enchanted Coal").query());
        assertEquals("Enchanted Coal", list.resolve("", "enchanted coal").query());
        assertEquals("Enchanted *", list.resolve("", "Enchanted Iron").query());
        assertNull(list.resolve("", "Super Enchanted Iron"));
    }
}
