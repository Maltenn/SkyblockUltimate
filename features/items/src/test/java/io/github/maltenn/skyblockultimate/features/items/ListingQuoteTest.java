package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static java.util.OptionalDouble.empty;
import static java.util.OptionalDouble.of;

import org.junit.jupiter.api.Test;

class ListingQuoteTest {
    private static ListingQuote round(long lowest) {
        return ListingQuote.quote(of(lowest), empty(), empty(), 1, true, false, "round", 25, .01);
    }

    @Test
    void tidyWholeStack() {
        assertEquals(1_230_000, round(1_234_567).price());
        assertEquals(999_000, round(1_000_000).price());
        assertEquals(12_400_000, round(12_500_000).price());
        assertEquals(56, round(57).price());
        assertEquals(999, round(1000).price());
        assertEquals(63_900, ListingQuote.quote(of(1000), empty(), empty(), 64, true, false, "round", 25, .01).price());
        assertEquals(50_000_000_000L, round(60_000_000_000L).price());
        assertEquals(0, round(1).price());
        assertEquals("no_data", round(1).flag());
        assertEquals("ok", round(99).flag());
    }

    @Test
    void roundPricesStopBelowAFeeStep() {
        assertEquals(9_999_999, round(10_150_000).price());
        assertEquals(9_799_999, round(10_150_000).net());
        assertEquals(100_000_000, round(100_900_000).price());
        assertEquals(10_100_000, exact(10_100_000, true).price());
        assertEquals(10_100_000, ListingQuote.quote(of(10_150_000), empty(), empty(), 1, false, false, "round", 25, .01)
                .price());
    }

    @Test
    void marketAndCap() {
        assertEquals("low_outlier", market(700_000).flag());
        assertEquals("above_usual", market(1_400_000).flag());
        assertEquals("ok", market(750_000).flag());
        assertEquals("ok", market(1_250_000).flag());
        var capped = ListingQuote.quote(of(1000), empty(), of(10), 64, true, true, "round", 25, .01);
        assertEquals("npc_cap", capped.flag());
        assertEquals(3200, capped.price());
    }

    private static ListingQuote market(long lowest) {
        return ListingQuote.quote(of(lowest), of(1_000_000), empty(), 1, true, false, "round", 25, .01);
    }

    private static ListingQuote exact(long price, boolean bin) {
        return ListingQuote.quote(of(price + 1), empty(), empty(), 1, bin, false, "one_coin", 25, .01);
    }

    @Test
    void feesOnSuggestedPrice() {
        assertEquals(1_234_566, exact(1_234_566, true).price());
        assertEquals(50_000, exact(5_000_000, true).fee());
        assertEquals(200_000, exact(10_000_000, true).fee());
        assertEquals(1_000_000, exact(50_000_000, true).fee());
        assertEquals(2_000_000, exact(100_000_000, true).fee());
        assertEquals(12_500_000, exact(500_000_000, true).fee());
        assertEquals(250_000, exact(5_000_000, false).fee());
        assertEquals(0, exact(900_000, true).claimTax());
        assertEquals(5000, exact(1_005_000, true).claimTax());
        assertEquals(50_000, exact(5_000_000, true).claimTax());
    }
}
