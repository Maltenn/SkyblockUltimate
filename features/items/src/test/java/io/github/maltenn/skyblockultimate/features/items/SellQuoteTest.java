package io.github.maltenn.skyblockultimate.features.items;

import static java.util.OptionalDouble.empty;
import static java.util.OptionalDouble.of;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SellQuoteTest {
    @Test
    void taxCanMoveTheWinnerFromOfferToNpc() {
        assertEquals("sell_order", SellQuote.quote(of(105), of(100), of(103), 1, 0, 2).orElseThrow().best());
        assertEquals("npc", SellQuote.quote(of(105), of(100), of(103), 1, 0.03, 2).orElseThrow().best());
        SellQuote taxed = SellQuote.quote(of(100.5), of(100), of(99.5), 1, .0125, 2).orElseThrow();
        assertEquals("npc", taxed.best());
        assertEquals(99.5, taxed.total());
        assertEquals(0.25625, taxed.gain(), 1e-8);
    }

    @Test
    void wideSpreadRanksAllThreeAfterTaxForTheWholeStack() {
        SellQuote q = SellQuote.quote(of(105), of(100), of(99.5), 64, .0125, 2).orElseThrow();
        assertEquals("sell_order", q.best());
        assertEquals("npc", q.second());
        assertEquals(6636, q.offer().orElseThrow(), 1e-8);
        assertEquals(6320, q.instant().orElseThrow(), 1e-8);
        assertEquals(6368, q.npc().orElseThrow());
        assertEquals(268, q.gain(), 1e-8);
    }

    @Test
    void belowThresholdTakesInstantButAtThresholdLists() {
        SellQuote q = SellQuote.quote(of(101), of(100), empty(), 10, .0125, 2).orElseThrow();
        assertEquals("insta_sell", q.best());
        assertEquals(987.5, q.total());
        assertEquals(0, q.gain());
        assertEquals("sell_order", SellQuote.quote(of(102), of(100), empty(), 10, .0125, 2).orElseThrow().best());
    }

    @Test
    void npcStillBeatsInstantWhenTheOfferIsNotWorthListing() {
        SellQuote q = SellQuote.quote(of(101), of(100), of(99.5), 10, .0125, 2).orElseThrow();
        assertEquals("npc", q.best());
        assertEquals(995, q.total());
        assertEquals("sell_order", q.second());
        assertEquals(0, q.gain());
    }

    @Test
    void crossedAndFlatBooksPreferImmediatePaymentEvenAtZeroThreshold() {
        for (double buy : new double[] {90, 100}) {
            SellQuote q = SellQuote.quote(of(buy), of(100), empty(), 1, 0, 0).orElseThrow();
            assertEquals("insta_sell", q.best());
            assertEquals(q.instant(), q.offer());
            assertEquals(0, q.gain());
        }
    }

    @Test
    void needsTwoKnownMethodsAndSkipsMissingSides() {
        assertTrue(SellQuote.quote(empty(), empty(), of(100), 1, 0, 2).isEmpty());
        assertTrue(SellQuote.quote(of(100), empty(), empty(), 1, 0, 2).isEmpty());
        assertTrue(SellQuote.quote(empty(), of(100), empty(), 1, 0, 2).isEmpty());
        assertEquals("npc", SellQuote.quote(empty(), of(100), of(99.5), 1, .0125, 2).orElseThrow().best());
        assertEquals("sell_order", SellQuote.quote(of(105), empty(), of(99.5), 1, .0125, 2).orElseThrow().best());
    }
}
