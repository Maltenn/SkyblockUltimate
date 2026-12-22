package io.github.maltenn.skyblockultimate.features.items;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.AuctionBrowserPatterns.*;

class AuctionBrowserPatternsTest {
    @Test
    void wholeLines() {
        for (var pattern : ALL) {
            for (String example : pattern.examples()) {
                assertTrue(pattern.compiled().matcher(example.strip()).matches(), example);
            }
        }
        assertTrue(SELECTED.compiled().matcher("   ▶ Legendary  ".strip()).matches());
        assertTrue(MORE.compiled().matcher("And 1 more option").matches());
        assertFalse(SELECTED.compiled().matcher("Highest Price").matches());
        assertFalse(SELLER.compiled().matcher("Seller:").matches());
        assertFalse(PAGE.compiled().matcher("(1/)").matches());
        assertFalse(ENDS.compiled().matcher("Ends in: ").matches());
    }
}
