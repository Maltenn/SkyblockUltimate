package io.github.maltenn.skyblockultimate.features.items;

import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.items.AuctionComparePatterns.*;
import static org.junit.jupiter.api.Assertions.*;

class AuctionComparePatternsTest {
    @Test
    void wholeLinesOnly() {
        for (var pattern : ALL) {
            assertTrue(pattern.examples().size() >= 2);
            for (var line : pattern.examples()) assertTrue(pattern.compiled().matcher(line).matches());
            for (var line : new String[]{"Bid of 100 coins placed", "Top bid: 12,500 coins by Alex",
                    "Damage: +120", "", "Confirm"}) {
                assertFalse(pattern.compiled().matcher(line).matches());
            }
        }
        var bin = BIN.compiled().matcher("Buy it now: 1,234,567 coins");
        assertTrue(bin.matches());
        assertEquals("1,234,567", bin.group("coins"));
        var bid = BID.compiled().matcher("Top bid: 30,000 coins");
        assertTrue(bid.matches());
        assertEquals("Top bid", bid.group("kind"));
        assertEquals("30,000", bid.group("coins"));
        for (String suffix : new String[]{"", "\""}) {
            var search = SEARCH_TITLE.compiled().matcher("Auctions: \"ice" + suffix);
            assertTrue(search.matches());
            assertEquals("ice", search.group("term"));
        }
    }
}
