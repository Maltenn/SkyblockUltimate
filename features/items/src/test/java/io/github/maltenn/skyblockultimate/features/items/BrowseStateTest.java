package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BrowseStateTest {
    private static MenuItem button(int slot, String name, String... lore) {
        return new MenuItem(slot, "paper", Optional.empty(), 1, name, List.of(lore));
    }

    static BrowseState state(int page, String sort) {
        return BrowseState.read(new Menu("auctions_browser", "Auctions Browser", Optional.empty(), 54, List.of(
                button(45, "Tools & Misc", "Currently browsing!"),
                button(46, "Previous Page", "(" + page + "/743)"),
                button(47, "Reset Settings"), button(48, "Search", "Filtered: bow"),
                button(49, "Go Back"), button(50, "Sort", "  ▶ " + sort),
                button(51, "Item Tier", "   ▶ Legendary", "And 2 more options"),
                button(52, "BIN Filter", " ▶ BIN Only"), button(53, "Next Page", "(" + page + "/743)"))));
    }

    @Test
    void buttonsAndArrows() {
        var s = state(3, "Lowest Price");
        assertEquals(3, s.page());
        assertEquals(743, s.pages());
        assertEquals(new BrowseState.Key("Tools & Misc", "Lowest Price", "Legendary", "BIN Only", "bow"), s.key());
        var labels = s.labels(true, true);
        assertEquals("Low", labels.get(50).text().orElseThrow());
        assertEquals("Leg", labels.get(51).text().orElseThrow());
        assertEquals("BIN", labels.get(52).text().orElseThrow());
        assertTrue(labels.get(47).highlight().isPresent());
        assertTrue(labels.get(50).highlight().isEmpty());
    }

    @Test
    void defaultsAndHiddenTier() {
        for (boolean hidden : List.of(true, false)) {
            var s = BrowseState.read(new Menu("auctions_browser", "Auctions Browser", Optional.empty(), 54, List.of(
                    button(12, "Sort", "▶ Highest Price"), button(51, "Item Tier",
                    hidden ? "  Common" : "▶ No filter", "And 3 more options"),
                    button(52, "BIN Filter", "▶ Show All"), button(48, "Search", "Filtered: "))));
            assertEquals(1, s.pages());
            assertEquals(hidden ? "?" : "No filter", s.key().tier());
            assertEquals(hidden, s.key().filtered());
            assertEquals("High", s.labels(true, true).get(12).text().orElseThrow());
            assertTrue(s.labels(true, true).get(12).highlight().isPresent());
        }
    }
}
