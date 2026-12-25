package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.DarkAuctionPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.domain.text.Confidence;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class DarkAuctionPatternsTest {
    @Test
    void observedExamplesHaveOneRoute() {
        var catalog = new PatternCatalog();
        catalog.observed("SkyHanni DarkAuctionItemDisplay.kt next-item", LOT);
        catalog.observed("SkyHanni DarkAuctionItemDisplay.kt highest-bid and ShortenCoins.kt", SOLD, UNSOLD);
        catalog.observed("SkyHanni 9.8.0 ScoreboardPattern.kt darkauction.currentitem", HEADER);
        for (var entry : catalog.entries()) {
            assertEquals(Confidence.OBSERVED, entry.confidence());
            var pattern = entry.declared();
            for (String example : pattern.examples()) {
                assertTrue(catalog.compiled(pattern).matcher(example).matches());
                assertEquals(pattern == SOLD || pattern == UNSOLD, result(example));
            }
        }
        assertEquals("Travel Scroll to Sirius", sidebar(List.of("Time Left: 11", "Current Item:", " Travel Scroll to Sirius")));
        assertNull(sidebar(List.of("Current Item:")));
        assertTrue(result(UNSOLD.examples().getFirst() + " Anything else"));
        assertTrue(LOT.compiled().matcher(LOT.examples().getFirst().replace("Nether Artifact",
                "Sirius' Personal Phone Number")).matches());
        for (String name : List.of("_", "1234567890123456")) {
            assertTrue(result(SOLD.examples().getFirst().replace("Player1", name)));
        }
    }

    @Test
    void noPlayerQuotesOrOtherNpcLines() {
        for (String line : List.of("[NPC] Lucius: You've purchased 15 items from the Dark Auction.",
                "[NPC] Sirius: Oink.", "[MVP+] Alex: " + SOLD.examples().getFirst(),
                "[MVP+] Alex: " + LOT.examples().getFirst(), SOLD.examples().getFirst().replace("Player1", "12345678901234567"))) {
            assertFalse(result(line));
            assertFalse(LOT.compiled().matcher(line).matches());
        }
    }
}
