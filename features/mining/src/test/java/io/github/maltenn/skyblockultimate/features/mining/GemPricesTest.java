package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import static io.github.maltenn.skyblockultimate.features.mining.Gem.Type.RUBY;

import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.features.mining.Gem.Tier;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import org.junit.jupiter.api.Test;

class GemPricesTest {
    private final FixedPrices market = new FixedPrices().name("CUSTOM", "Rough Ruby Gemstone")
            .bazaar("CUSTOM", 8, 2).npc("CUSTOM", 3).bazaar("FLAWED_RUBY_GEM", 600, 160);
    private final GemPrices prices = new GemPrices(market);

    @Test
    void highestUnitPriceWithCheapestCraftOnTie() {
        assertEquals(Tier.ROUGH, prices.best(RUBY, "insta_sell").orElseThrow().tier());
        market.bazaar("FINE_RUBY_GEM", 10000, 25600);
        assertEquals(Tier.FINE, prices.best(RUBY, "insta_sell").orElseThrow().tier());
        assertEquals("Ruby → Fine · pays 4 per rough gem", prices.advice(RUBY));
        assertEquals(Tier.FINE, prices.choose(RUBY, "insta_sell", "flawless").orElseThrow().tier());
        assertEquals(8, prices.best(RUBY, "sell_order").orElseThrow().perRough());
    }

    @Test
    void bestSourceAndMissingPrices() {
        assertEquals(3, prices.best(RUBY, "best").orElseThrow().perRough());
        market.npc("CUSTOM", 1);
        assertEquals(2, prices.best(RUBY, "best").orElseThrow().perRough());
        market.npc("ROUGH_JADE_GEM", 0);
        assertFalse(prices.best(Gem.Type.JADE, "best").isPresent());
        assertTrue(prices.perRough(RUBY, "best", Tier.PERFECT).isEmpty());
    }

    @Test
    void aRememberedQuoteFollowsTheSettingAndTheMarket() {
        var market = new FixedPrices().bazaar("ROUGH_JADE_GEM", 4, 1).npc("ROUGH_JADE_GEM", 3);
        var prices = new GemPrices(market);
        assertEquals(1, prices.current(Gem.Type.JADE, "insta_sell", "rough").orElseThrow().perRough());
        assertEquals(3, prices.current(Gem.Type.JADE, "npc", "rough").orElseThrow().perRough());
        assertTrue(prices.current(Gem.Type.JADE, "npc", "flawed").isPresent());
        market.npc("ROUGH_JADE_GEM", 5);
        prices.forget();
        assertEquals(5, prices.current(Gem.Type.JADE, "npc", "rough").orElseThrow().perRough());
    }

    @Test
    void automaticFollowsTheProfileAndAChoiceWins() {
        assertEquals("insta_sell", prices.source("auto"));
        market.valuation(Valuation.NPC);
        assertEquals("npc", prices.source("auto"));
        for (String chosen : new String[] {"insta_sell", "sell_order", "npc", "best"}) {
            assertEquals(chosen, prices.source(chosen));
        }
        // Every size pays an NPC the same per Rough: crafting gains nothing, so advise none.
        market.npc("FLAWED_RUBY_GEM", 240).npc("FINE_RUBY_GEM", 19_200);
        assertEquals("Ruby → Rough · pays 3 per rough gem", prices.advice(RUBY, prices.best(RUBY, "npc").orElseThrow()));
    }
}
