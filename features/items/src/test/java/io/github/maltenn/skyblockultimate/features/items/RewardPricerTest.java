package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.RewardPricer.PriceMode.*;

import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.*;
import org.junit.jupiter.api.Test;

class RewardPricerTest {
    private final FixedPrices prices = new FixedPrices();
    private final RewardPricer pricer = new RewardPricer(prices);

    @Test void sources() {
        prices.bazaar("ENCHANTMENT_BLAST_PROTECTION_6", 100, 90).name("STONE", "Rock")
                .lowestBin("STONE", 5).npc("STONE", 8);
        var read = RewardScreen.fromChat(ExperimentTask.SUPERPAIRS, List.of("Blast Protection VI", "Rock"));
        assertEquals(98, pricer.quote(read, SELL, Map.of()).loot());
        assertEquals(108, pricer.quote(read, BUY, Map.of()).loot());
        prices.averageBin("STONE", 15, 12);
        assertEquals(105, pricer.quote(read, SELL, Map.of()).loot());
    }

    @Test void estimatesAndUnknowns() {
        prices.lowestBin("GUARDIAN;4", 100).lowestBin("GUARDIAN;2", 70).bazaar("GRAND_EXP_BOTTLE", 7, 5);
        var read = RewardScreen.fromChat(ExperimentTask.SUPERPAIRS,
                List.of("Guardian", "Grand Experience Bottle", "Experiment the Fish", "Unknown"));
        var q = pricer.quote(read, SELL, Map.of());
        assertTrue(q.unpriced());
        assertEquals(95, q.loot());
        assertEquals(List.of("rarity unknown", "~", "no market", "no market"),
                q.lines().stream().map(RewardPricer.Priced::note).toList());
        assertEquals(0, q.lines().get(2).value());
        assertEquals(160, pricer.quote(read, SELL, Map.of("GUARDIAN;4", 1, "GRAND_EXP_BOTTLE", 12)).loot());
    }

    @Test
    void npcValuation() {
        prices.valuation(Valuation.NPC);
        prices.name("STONE", "Rock").lowestBin("STONE", 50).npc("STONE", 8)
                .bazaar("ENCHANTMENT_BLAST_PROTECTION_6", 100, 90).lowestBin("GUARDIAN;4", 300);
        var read = RewardScreen.fromChat(ExperimentTask.SUPERPAIRS, List.of("Blast Protection VI", "Rock"));
        var quote = pricer.quote(read, SELL, Map.of());
        assertEquals(8, quote.loot());
        assertEquals("no price", ExperimentCard.value(quote.lines().getFirst()));
        assertEquals("8+ NPC", ExperimentCard.total(quote));
        assertEquals(150, pricer.quote(read, BUY, Map.of()).loot());
    }
}
