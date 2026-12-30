package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.AccessoryBag.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.*;
import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.items.AccessoryAdviceTest.*;
import static io.github.maltenn.skyblockultimate.features.items.AccessoryCards.*;
import static io.github.maltenn.skyblockultimate.features.items.AccessoryBagReadTest.stack;
import io.github.maltenn.skyblockultimate.api.ui.Element;

class AccessoryCardsTest {
    @Test void quietMarksAndLimits() {
        var prices = new FixedPrices().lowestBin("A", 60).lowestBin("B", 30).lowestBin(RING, 100);
        var empty = book(List.of());
        assertSame(Element.EMPTY, panel(AccessoryFixture.advice(empty, prices, ITEMS, true, 125, .01), empty, Optional.empty(), 3, true));
        var book = book(List.of(), dye(11, "A"), dye(14, "B"));
        var advice = AccessoryFixture.advice(book, prices, ITEMS, false, 125, .01);
        var marks = marks(advice, 1, 2);
        assertEquals("1", marks.get(14).text().orElseThrow());
        assertEquals("2", marks.get(11).text().orElseThrow());
        assertTrue(marks(advice, 1, 0).isEmpty());
        var card = panel(advice, book, Optional.empty(), 1, true).toString();
        assertTrue(card.contains("10/AP"));
        assertFalse(card.contains("20/AP") || card.contains("Open pages") || card.contains("Duplicates") || card.contains("Needs a slot"));
        assertTrue(hover(advice.details.get(new AccessoryAdvice.Position(1, 14)), Optional.empty()).toString().contains("Get it"));
        book.put(new Page(List.of(owned(10, TAL, Rarity.COMMON), owned(12, RING, Rarity.UNCOMMON)),
                List.of(dye(14, "B")), Optional.of(new Slots(2, 2)), 1, 3, ""), 20);
        advice = AccessoryFixture.advice(book, prices, ITEMS, false, 125, .01);
        card = panel(advice, book, Optional.empty(), 3, true).toString();
        assertTrue(card.contains("Open pages 2–3") && card.contains("Needs a slot") && card.contains("Duplicates"));
        assertEquals("×", marks(advice, 1, 2).get(10).text().orElseThrow());
        assertNull(marks(advice, 1, 2).get(14), "no rank for what has no slot");
    }

    @Test void aFullBagPutsWhatFitsFirst() {
        var prices = new FixedPrices().lowestBin("A", 60).lowestBin(AccessoryAdvice.RECOMBOBULATOR, 4_000_000);
        var book = book(List.of(owned(12, RING, Rarity.UNCOMMON)), dye(14, "A"));
        assertEquals("A", AccessoryFixture.advice(book, prices, ITEMS, true, 125, .01).top().orElseThrow().target());
        book.put(new Page(List.of(owned(12, RING, Rarity.UNCOMMON)), List.of(dye(14, "A")),
                Optional.of(new Slots(3, 3)), 1, 1, ""), 20);
        var advice = AccessoryFixture.advice(book, prices, ITEMS, true, 125, .01);
        assertEquals(AccessoryAdvice.Kind.RECOMB, advice.top().orElseThrow().kind());
        var marks = marks(advice, 1, 5);
        assertEquals("1", marks.get(12).text().orElseThrow());
        assertNull(marks.get(14));
        String card = panel(advice, book, advice.plan(10_000_000, 0), 5, true).toString();
        assertTrue(card.indexOf("Recomb") < card.indexOf("Needs a slot") && card.indexOf("Needs a slot") < card.indexOf("text=A,"), card);
        assertFalse(card.contains("Full"));
        book.put(new Page(List.of(), List.of(dye(14, "A")), Optional.of(new Slots(3, 3)), 1, 1, ""), 30);
        assertTrue(AccessoryFixture.advice(book, prices, ITEMS, true, 125, .01).top().isEmpty(), "nothing can be done now");
    }

    @Test void status() {
        var ring = stack(RING, Rarity.UNCOMMON, false);
        assertTrue(tooltip(null, ring).isEmpty());
        var advice = AccessoryFixture.advice(book(List.of(owned(10, RING, Rarity.UNCOMMON))),
                new FixedPrices().lowestBin(WITHER, 12000), ITEMS, true, 125, .01);
        assertEquals("Already owned", tooltip(advice, ring).getFirst().text());
        assertEquals("You own a higher tier", tooltip(advice, stack(TAL, Rarity.COMMON, false)).getFirst().text());
        assertEquals("Upgrade · +3 AP", tooltip(advice, stack("SCAVENGER_ARTIFACT", Rarity.RARE, false)).getFirst().text());
        assertEquals("New · +12 AP · 1k/AP", tooltip(advice, stack(WITHER, Rarity.EPIC, false)).getFirst().text());
    }
}
