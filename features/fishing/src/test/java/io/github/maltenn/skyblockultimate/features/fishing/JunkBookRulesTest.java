package io.github.maltenn.skyblockultimate.features.fishing;

import static io.github.maltenn.skyblockultimate.features.fishing.JunkBookRules.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import java.util.*;
import org.junit.jupiter.api.Test;

class JunkBookRulesTest {
    static SkyblockItem book(int count, String data, String... lines) {
        return ItemReader.read(ItemReader.parseJson("{\"id\":\"ENCHANTED_BOOK\",\"enchantments\":{" + data + "}}"),
                "Enchanted Book", List.of(lines), count).orElseThrow();
    }

    private final SkyblockItem single = book(1, "\"corruption\":1", "Corruption 1");
    private final List<Entry> junk = parse("Corruption I");

    @Test
    void listSyntax() {
        assertEquals(List.of(new Entry("corruption", OptionalInt.of(1)), new Entry("corruption", OptionalInt.of(1)),
                new Entry("corruption", OptionalInt.empty()), new Entry("frail", OptionalInt.of(6)),
                new Entry("nopainnogain", OptionalInt.of(1))),
                parse("Corruption I, corruption 1 ,Corruption, ENCHANTMENT_FRAIL_6, ,No Pain No Gain I"));
    }

    @Test
    void aliasesAndLevels() {
        Book one = books(single).getFirst();
        Book five = books(book(1, "\"corruption\":5")).getFirst();
        assertTrue(listed(one, parse("Corruption")));
        assertTrue(listed(five, parse("Corruption")));
        assertTrue(listed(one, junk));
        assertFalse(listed(five, junk));
        assertTrue(listed(books(book(1, "\"bobbin_time\":3")).getFirst(), parse("Bobbin' Time III")));
        Book alias = books(book(1, "\"ultimate_wise\":1", "Combinable in Anvil", "Different Name I")).getFirst();
        assertTrue(listed(alias, parse("Wise")));
        assertTrue(listed(alias, parse("Different Name 1")));
        assertTrue(listed(alias, parse("enchantment_ultimate_wise_1")));
        assertEquals("ENCHANTMENT_ULTIMATE_WISE_1", alias.priceKey());
    }

    @Test
    void priceMustBeKnownAndStrictlyBelowThreshold() {
        assertEquals(Reason.LISTED, judge(single, junk, List.of(), 0, k -> OptionalDouble.empty()).orElseThrow().reason());
        assertTrue(judge(single, junk, junk, 20000, k -> OptionalDouble.of(3000)).isEmpty());
        assertEquals(Reason.CHEAP, judge(single, List.of(), List.of(), 20000,
                k -> OptionalDouble.of(3000)).orElseThrow().reason());
        for (int price : List.of(20000, 25000)) {
            assertTrue(judge(single, List.of(), List.of(), 20000, k -> OptionalDouble.of(price)).isEmpty());
        }
        assertTrue(judge(single, List.of(), List.of(), 0, k -> OptionalDouble.of(3000)).isEmpty());
        assertTrue(judge(single, List.of(), List.of(), 20000, k -> OptionalDouble.empty()).isEmpty());
    }

    @Test
    void considersEveryEnchant() {
        var pair = book(1, "\"corruption\":1,\"frail\":6", "Corruption I");
        var both = parse("Corruption, Frail");
        assertTrue(judge(pair, junk, List.of(), 20000,
                k -> OptionalDouble.of(k.endsWith("_6") ? 25000 : 100)).isEmpty());
        assertTrue(judge(pair, junk, List.of(), 20000,
                k -> k.endsWith("_6") ? OptionalDouble.empty() : OptionalDouble.of(100)).isEmpty());
        assertTrue(judge(pair, both, parse("Frail"), 20000, k -> OptionalDouble.of(100)).isEmpty());
        var result = judge(pair, both, List.of(), 20000, k -> OptionalDouble.of(11000)).orElseThrow();
        assertEquals(Reason.LISTED, result.reason());
        assertEquals(22000, result.each().orElseThrow());
        assertTrue(judge(pair, junk, List.of(), 20000, k -> OptionalDouble.of(11000)).isEmpty());
    }

    @Test
    void loreFallbackIsLimitedToBookHeader() {
        var fallback = book(1, "", "Corruption 1");
        assertTrue(judge(fallback, junk, List.of(), 20000, k -> fail()).orElseThrow().each().isEmpty());
        assertTrue(books(book(1, "", "", "Corruption I")).isEmpty());
        assertTrue(books(ItemReader.read(ItemReader.parseJson("{\"id\":\"STONE\"}"), "Stone",
                List.of("Corruption I"), 1).orElseThrow()).isEmpty());
    }

    @Test
    void formatting() {
        assertEquals("IX", roman(9));
        assertEquals("X", roman(10));
        assertEquals("11", roman(11));
        assertEquals("950", coins(950));
        assertEquals("3.2k", coins(3200));
        assertEquals("20k", coins(20000));
        assertEquals("1.5M", coins(1500000));
    }
}
