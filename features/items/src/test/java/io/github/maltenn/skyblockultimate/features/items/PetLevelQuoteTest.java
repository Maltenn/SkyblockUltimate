package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.api.item.Rarity.*;

import io.github.maltenn.skyblockultimate.api.item.PetLeveling;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import org.junit.jupiter.api.Test;

class PetLevelQuoteTest {
    private final FixedPrices prices = new FixedPrices().lowestBin("BLUE_WHALE;4", 1e6);

    private PetLevelQuote whale() {
        return PetLevelQuote.step("BLUE_WHALE", LEGENDARY, 1, 100, prices, 1);
    }

    @Test
    void guardedSaleAfterBothFees() {
        assertEquals(5624785, new PetLeveling("BEE", COMMON).totalFor(100));
        assertEquals(25353230, new PetLeveling("BLUE_WHALE", LEGENDARY).totalFor(100));
        prices.lowestBin("BLUE_WHALE;4+100", 46e6);
        assertTrue(whale().rough());
        assertEquals(46e6, whale().sale());
        prices.averageBin("BLUE_WHALE;4+100", 45e6, 0).averageBin("BLUE_WHALE;4", 500000, 0);
        var q = whale();
        assertFalse(q.rough());
        assertEquals(45e6, q.sale());
        assertEquals(43650000, q.net().orElseThrow());
        assertEquals(42650000, q.gain().orElseThrow());
        assertEquals("1.68", PetLevelQuote.perXp(q.coinsPerXp().orElseThrow()));
    }

    @Test
    void curvesAndFactors() {
        prices.lowestBin("REINDEER;3", 1e6).lowestBin("REINDEER;3+100", 20e6);
        var raw = PetLevelQuote.step("REINDEER", EPIC, 1, 100, prices, 1);
        var pick = PetLevelQuote.step("REINDEER", EPIC, 1, 100, prices, 2);
        assertEquals(new PetLeveling("REINDEER", EPIC).totalFor(100), raw.xp());
        assertNotEquals(25353230, raw.xp());
        assertEquals(raw.xp() / 2, pick.xp());
        assertEquals(raw.coinsPerXp().orElseThrow() * 2, pick.coinsPerXp().orElseThrow());
    }

    @Test
    void dragonStep() {
        prices.lowestBin("GOLDEN_DRAGON;4+100", 600e6).averageBin("GOLDEN_DRAGON;4+100", 550e6, 0)
                .lowestBin("GOLDEN_DRAGON;4+200", 900e6);
        var q = PetLevelQuote.step("GOLDEN_DRAGON", LEGENDARY, 100, 200, prices, 1);
        assertEquals(550e6, q.buy().orElseThrow());
        assertEquals(900e6, q.sale());
        assertEquals(new PetLeveling("GOLDEN_DRAGON", LEGENDARY).totalFor(200) - 25353230, q.xp());
    }

    @Test
    void missingAndLoss() {
        assertTrue(whale().net().isEmpty());
        assertTrue(whale().gain().isEmpty());
        assertTrue(whale().coinsPerXp().isEmpty());
        prices.lowestBin("BLUE_WHALE;4+100", Double.NaN).averageBin("BLUE_WHALE;4+100", 0, 0);
        assertTrue(whale().net().isEmpty());
        prices.averageBin("BLUE_WHALE;4+100", 100000, 0);
        assertTrue(whale().gain().orElseThrow() < 0);
        assertTrue(PetLevelQuote.perXp(whale().coinsPerXp().orElseThrow()).startsWith("-"));
        assertEquals("<0.01", PetLevelQuote.perXp(.001));
        assertEquals("0.00", PetLevelQuote.perXp(0));
        assertEquals("-1.20", PetLevelQuote.perXp(-1.2));
    }
}
