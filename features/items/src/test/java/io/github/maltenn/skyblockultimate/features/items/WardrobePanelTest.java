package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.SetBook.Kind.*;
import static io.github.maltenn.skyblockultimate.features.items.WardrobeFixtures.*;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.price.Valuation;

class WardrobePanelTest extends WardrobeSession {
    @Test void quietFilteredAndLimited() {
        var settings = game.kernel().settings();
        assertEquals(Element.EMPTY, WardrobePanel.overview(new WardrobeBook(), ARMOR, 1, new SetBook(), settings, new HashMap<>(),
                Element.EMPTY, null));
        var first = page(1, 3, true);
        open(first);
        var panel = feature.panel(contents(first)).toString();
        assertTrue(panel.contains("GEAR_3_0"));
        assertFalse(panel.contains("Locked") || panel.contains("text=Empty"));
        settings.set(Wardrobe.HIDE_EMPTY, false);
        settings.set(Wardrobe.HIDE_LOCKED, false);
        settings.set(Wardrobe.PANEL_ROWS, 4L);
        panel = feature.panel(contents(first)).toString();
        assertTrue(panel.contains("Locked") && panel.contains("Empty") && panel.contains("+5 more"));
        var second = page(2, 3);
        open(second);
        assertTrue(feature.panel(contents(second)).toString().contains("p1"));
    }

    @Test void sameColumnAndShift() {
        var first = page(1, 3);
        open(first);
        feature.panel(contents(first));
        var selector = first.item(36).orElseThrow();
        var card = feature.hover(first, selector, false);
        assertEquals(card, feature.hover(first, first.item(27).orElseThrow(), false));
        // Nothing here has a price: the pieces stand alone, without a total.
        assertFalse(card.toString().contains("text=?"));
        assertFalse(card.toString().contains("Total"));
        assertFalse(card.toString().contains("Sea Creature Chance"));
        assertTrue(feature.hover(first, selector, true).toString().contains("Sea Creature Chance"));
        assertEquals(Element.EMPTY, feature.hover(first, first.item(53).orElseThrow(), true));
        assertEquals(Element.EMPTY, feature.hover(SetBookTest.recorded(), selector, false));
        assertTrue(values.get(Wardrobe.VALUE).isEmpty());
    }

    @Test void npcTotalRequiresFourQuotes() {
        var first = page(1, 3);
        game.prices().valuation(Valuation.NPC);
        for (int i = 0; i < 4; i++) game.prices().npc("GEAR_3_" + i, 25);
        open(first);
        feature.panel(contents(first));
        assertEquals(100L, values.get(Wardrobe.VALUE).orElseThrow());
        assertTrue(feature.hover(first, first.item(2).orElseThrow(), false).toString().contains("Total"));
    }
}
