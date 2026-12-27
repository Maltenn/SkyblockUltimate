package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.price.AuctionFees;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ListingFeesTest {
    @Test
    void commandAnswersAnyPrice() {
        assertEquals("You keep 12,125,000 of 12.5M · fee to list 250k, to collect 125k", ListingFees.command("12.5m", .01));
        assertEquals("You keep 12,125,000 of 12.5M · fee to list 250k, to collect 125k",
                ListingFees.command("12,500,000", .01));
        assertEquals("You keep 4,700,000 of 5M · fee to list 250k, to collect 50k", ListingFees.command("5m auction", .01));
        assertEquals("You keep 9,700,000 of 10M · fee to list 200k, to collect 100k · 9,999,999 keeps 9,799,999",
                ListingFees.command("10M", .01));
        for (String wrong : new String[] {"", "abc", "0", "51b", "-5", "keep", "keep 50b"}) {
            assertThrows(IllegalArgumentException.class, () -> ListingFees.command(wrong, .01), wrong);
        }
    }

    @Test
    void timeEstimatesStaySeparateFromPriceRates() {
        assertEquals("You keep 439,800 of 500k · fee to list 60,200, to collect 0 · 14 days ~55,200",
                ListingFees.command("500k 14d", .01));
        assertEquals("You keep 474,955 of 500k · fee to list 25,045, to collect 0 · 6 hours ~45",
                ListingFees.command("500k auction 6H", .01));
        assertEquals(ListingFees.command("500k auction 6h", .01), ListingFees.command("500k 6h auction", .01));
        assertEquals("List a BIN for 1,000,000 to keep 988.8k · fee to list 11,200 · 2 days ~1,200",
                ListingFees.command("keep 988800 2d", .01));
        assertTrue(ListingFees.command("10m 1d", .01).endsWith("9,999,999 keeps 9,799,649"));
        assertTrue(ListingFees.command("keep 500k 3d", .01).startsWith("Unknown fee"));
        assertTrue(ListingFees.command("500k 83h", .01).startsWith("Unknown fee"));
        assertTrue(ListingFees.command("500k 84h", .01).endsWith("~4,800"));
        assertTrue(ListingFees.command("500k 7d", .01).endsWith("~21,600"));
        for (String wrong : new String[] {"1m 0h", "1m 15d", "1m 1h 2h", "1m 2", "keep 1m auction"}) {
            assertTrue(assertThrows(IllegalArgumentException.class, () -> ListingFees.command(wrong, .01))
                    .getMessage().contains("/sbu fee"));
        }
    }

    @Test
    void theLowestPriceThatKeepsAnAmount() {
        assertEquals(1_000_000, ListingFees.priceToKeep(990_000, .01));
        assertEquals(9_948_980, ListingFees.priceToKeep(9_750_000, .01));
        assertEquals(10_309_279, ListingFees.priceToKeep(10_000_000, .01));
        for (long want : new long[] {1, 500, 989_999, 990_001, 995_000, 1_000_000, 9_799_999, 9_800_001,
                96_999_999, 97_000_001, 1_000_000_000}) {
            long price = ListingFees.priceToKeep(want, .01);
            assertTrue(ListingFees.keep(price, true, .01) >= want - .01, "keeps " + want);
            assertTrue(price == 1 || ListingFees.keep(price - 1, true, .01) < want, "lowest for " + want);
        }
    }

    @Test
    void justOverAStepIsNeverBetter() {
        assertEquals(9_999_999, ListingFees.best(9_999_999, .01));
        assertEquals(9_999_999, ListingFees.best(10_100_000, .01));
        assertEquals(10_200_000, ListingFees.best(10_200_000, .01));
        assertEquals(100_000_000, ListingFees.best(100_000_000, .01));
        assertEquals(100_000_000, ListingFees.best(100_500_000, .01));
        assertEquals(101_000_000, ListingFees.best(101_000_000, .01));
    }

    /** Derpy: only the tax on collecting is four times as high, and it still leaves a million. */
    @Test
    void quadTaxes() {
        assertEquals("You keep 47,000,000 of 50M · fee to list 1M, to collect 2M · Quad Taxes: +1.5M if you collect after this term",
                ListingFees.command("50m", .04));
        assertEquals("You keep 990,000 of 1M · fee to list 10k, to collect 0", ListingFees.command("1m", .04));
        assertEquals(1_000_000, 1_020_000 - AuctionFees.claim(1_020_000, .04), "the floor stays");
        assertEquals(Optional.empty(), ListingFees.later(3_000_000, .04), "90k is not worth a wait of days");
        assertEquals(Optional.empty(), ListingFees.later(500_000_000, .01));
        assertTrue(ListingFees.command("keep 47m", .04).startsWith("List a BIN for 50,000,000 to keep 47M"));
        for (long want = 900_000; want < 200_000_000; want = want * 11 / 10) {
            long price = ListingFees.priceToKeep(want, .04);
            assertTrue(ListingFees.keep(price, true, .04) >= want - .01, "keeps " + want);
            assertTrue(ListingFees.keep(price - 1, true, .04) < want, "lowest for " + want);
        }
    }
}
