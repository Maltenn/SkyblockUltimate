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
    void timeEstimatesStaySeparateFromPriceRates() {
        assertEquals("You keep 439,800 of 500k · fee to list 60,200, to collect 0 · 14 days ~55,200",
                ListingFees.command("500k 14d"));
        assertEquals("You keep 474,955 of 500k · fee to list 25,045, to collect 0 · 6 hours ~45",
                ListingFees.command("500k auction 6H"));
        assertEquals(ListingFees.command("500k auction 6h"), ListingFees.command("500k 6h auction"));
        assertEquals("List a BIN for 1,000,000 to keep 988.8k · fee to list 11,200 · 2 days ~1,200",
                ListingFees.command("keep 988800 2d"));
        assertTrue(ListingFees.command("10m 1d").endsWith("9,999,999 keeps 9,799,649"));
        assertTrue(ListingFees.command("keep 500k 3d").startsWith("Unknown fee"));
        assertTrue(ListingFees.command("500k 83h").startsWith("Unknown fee"));
        assertTrue(ListingFees.command("500k 84h").endsWith("~4,800"));
        assertTrue(ListingFees.command("500k 7d").endsWith("~21,600"));
        for (String wrong : new String[] {"1m 0h", "1m 15d", "1m 1h 2h", "1m 2", "keep 1m auction"}) {
            assertTrue(assertThrows(IllegalArgumentException.class, () -> ListingFees.command(wrong))
                    .getMessage().contains("/sbu fee"));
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
