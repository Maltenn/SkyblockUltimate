package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.*;
class FortuneAdviceTest {
    /** A Gold medal trades for 16 tickets, and an NPC pays 10,000 for each: docs/game/guides/jacobs-contests.md. */
    @Test void aTicketSellsAfterTaxAndNeverBelowAnNpc() {
        var prices = new io.github.maltenn.skyblockultimate.testkit.FixedPrices().npc("JACOBS_TICKET", 10_000)
                .bazaar("JACOBS_TICKET", 21_000, 20_000);
        assertEquals(19_750, AnitaPlan.ticketSale(prices, 125).getAsDouble(), 1e-6);
        prices.bazaar("JACOBS_TICKET", 10_500, 9_000);
        assertEquals(10_000, AnitaPlan.ticketSale(prices, 125).getAsDouble());
        assertEquals(10_000, AnitaPlan.ticketSale(new io.github.maltenn.skyblockultimate.testkit.FixedPrices()
                .npc("JACOBS_TICKET", 10_000), 125).getAsDouble(), "no Bazaar price yet");
    }

    @Test void rankOnlyKnownPrices() {
        var tier = new FortuneSnapshot.Anita(12, 4, "2 Gold", 100);
        var plot = OptionalDouble.of(1_200_000);
        var tickets = OptionalDouble.of(20_000);
        var sold = OptionalDouble.of(15_000);
        var options = FortuneAdvice.rank(3, 12, plot, tier, tickets, sold);
        assertEquals("Plot +3", options.getFirst().step());
        assertEquals(400_000, options.getFirst().per());
        assertEquals((100 * 20_000 + 2 * 16 * 15_000) / 4.0, options.getLast().per());
        assertEquals("2 Gold, 100 tickets", options.getLast().cost());
        assertEquals("Plot", FortuneAdvice.rank(3, 12, OptionalDouble.empty(), tier, tickets, sold).getLast().label());
        assertTrue(FortuneAdvice.rank(3, 12, plot, tier, OptionalDouble.empty(), sold).getLast().coins().isEmpty());
        var first = FortuneAdvice.rank(0, 0, plot, new FortuneSnapshot.Anita(0, 4, "1 Gold", 0), tickets, sold);
        assertEquals("1 Gold", first.getFirst().cost(), "the first tier takes no tickets");
        assertEquals(60_000, first.getFirst().per());
        assertTrue(FortuneAdvice.rank(3, 0, OptionalDouble.empty(), null, tickets, sold).isEmpty());
    }
}
