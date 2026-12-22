package io.github.maltenn.skyblockultimate.features.items;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.BrowseFilter.Reason.*;
import static io.github.maltenn.skyblockultimate.features.items.BrowseMemoryTest.entry;

class BrowseFilterTest {
    @Test
    void independentAndCombined() {
        var bid = entry(1, "A", 800, true, "[VIP] Alex", 61);
        var bin = entry(1, "B", 800, false, "Refreshing...", 61);
        var v = new FairPrice.Verdict(FairPrice.Level.CHEAP, -20, 1000, "3d", true, "bid can rise");
        var names = BrowseFilter.sellers("aLEX, Bob; Refreshing...");
        var none = BrowseFilter.sellers("");
        assertEquals(KEEP, new BrowseFilter(0, 0, false, none, 0).check(bid, v, 0));
        assertEquals(PRICE, new BrowseFilter(0, 799, false, none, 0).check(bid, v, 0));
        assertEquals(DISCOUNT, new BrowseFilter(21, 0, false, none, 0).check(bid, v, 0));
        assertEquals(UNCERTAIN, new BrowseFilter(0, 0, true, none, 0).check(bid, v, 0));
        assertEquals(SELLER, new BrowseFilter(0, 0, false, names, 0).check(bid, v, 0));
        assertEquals(ENDING, new BrowseFilter(0, 0, false, none, 1).check(bid, v, 0));
        assertEquals(KEEP, new BrowseFilter(20, 800, false, none, 1).check(bid, v, 1));
        assertEquals(KEEP, new BrowseFilter(20, 800, false, names, 1).check(bin, v, 0));
    }
}
