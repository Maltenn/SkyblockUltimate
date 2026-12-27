package io.github.maltenn.skyblockultimate.api.price;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class AuctionFeesTest {
    @Test
    void eachBracketAndTheClaimLimit() {
        assertEquals(990, AuctionFees.afterBin(1000, .01), 1e-6);
        assertEquals(990_000, AuctionFees.afterBin(1_000_000, .01), 1e-6);
        assertEquals(5000, AuctionFees.claim(1_005_000, .01), 1e-6);
        assertEquals(4_900_000, AuctionFees.afterBin(5_000_000, .01), 1e-6);
        assertEquals(9_700_000, AuctionFees.afterBin(10_000_000, .01), 1e-6);
        assertEquals(97_000_000, AuctionFees.afterBin(100_000_000, .01), 1e-6);
        assertEquals(193_000_000, AuctionFees.afterBin(200_000_000, .01), 1e-6);
        assertEquals(0, AuctionFees.afterBin(0, .01));
    }
}
