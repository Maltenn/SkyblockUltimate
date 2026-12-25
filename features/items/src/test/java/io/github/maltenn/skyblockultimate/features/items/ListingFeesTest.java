package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ListingFeesTest {
    @Test
    void commandAnswersAnyPrice() {
        assertEquals("You keep 12,125,000 of 12.5M · fee to list 250k, to collect 125k", ListingFees.command("12.5m"));
        assertEquals("You keep 12,125,000 of 12.5M · fee to list 250k, to collect 125k",
                ListingFees.command("12,500,000"));
        assertEquals("You keep 4,700,000 of 5M · fee to list 250k, to collect 50k", ListingFees.command("5m auction"));
        assertEquals("You keep 9,700,000 of 10M · fee to list 200k, to collect 100k · 9,999,999 keeps 9,799,999",
                ListingFees.command("10M"));
        for (String wrong : new String[] {"", "abc", "0", "51b", "-5", "keep", "keep 50b"}) {
            assertThrows(IllegalArgumentException.class, () -> ListingFees.command(wrong), wrong);
        }
    }

    @Test
    void theLowestPriceThatKeepsAnAmount() {
        assertEquals(1_000_000, ListingFees.priceToKeep(990_000));
        assertEquals(9_948_980, ListingFees.priceToKeep(9_750_000));
        assertEquals(10_309_279, ListingFees.priceToKeep(10_000_000));
        for (long want : new long[] {1, 500, 989_999, 990_001, 995_000, 1_000_000, 9_799_999, 9_800_001,
                96_999_999, 97_000_001, 1_000_000_000}) {
            long price = ListingFees.priceToKeep(want);
            assertTrue(ListingFees.keep(price, true) >= want - .01, "keeps " + want);
            assertTrue(price == 1 || ListingFees.keep(price - 1, true) < want, "lowest for " + want);
        }
    }

    @Test
    void justOverAStepIsNeverBetter() {
        assertEquals(9_999_999, ListingFees.best(9_999_999));
        assertEquals(9_999_999, ListingFees.best(10_100_000));
        assertEquals(10_200_000, ListingFees.best(10_200_000));
        assertEquals(100_000_000, ListingFees.best(100_000_000));
        assertEquals(100_000_000, ListingFees.best(100_500_000));
        assertEquals(101_000_000, ListingFees.best(101_000_000));
    }
}
