package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class FossilLedgerTest {
    private final FixedPrices prices = new FixedPrices().bazaar("SUSPICIOUS_SCRAP", 10000, 5000)
            .name("TUSK", "Tusk Fossil").lowestBin("TUSK", 50000)
            .bazaar("ENCHANTMENT_FORTUNE_4", 5000, 3000);
    private final FossilLoot.Dig dig = new FossilLoot.Dig(List.of(new FossilLoot.Item("Tusk Fossil", 1),
            new FossilLoot.Item("Enchanted Book (Fortune IV)", 2)), 12, 400, false);

    private FossilLedger quote(String mode, String dust) {
        return FossilLedger.quote(dig, Optional.empty(), prices, new FossilLedger.Config(mode, dust, 0.5));
    }

    @Test
    void marketAndExchange() {
        var buy = quote("buy", "scrap");
        assertEquals(47400, buy.profit());
        assertEquals(1200, buy.dustCoins());
        assertEquals(200, buy.powderCoins());
        assertEquals(1, buy.fossils());
        assertFalse(buy.partial());
        assertFalse(buy.hover(20000).contains("Fortune"));
        assertEquals(51800, quote("sell", "scrap").profit());
        assertEquals(56800, quote("free", "scrap").profit());
        assertEquals(56200, quote("free", "none").profit());
    }

    @Test
    void missingPricesAndBareBook() {
        var missing = FossilLedger.quote(new FossilLoot.Dig(List.of(new FossilLoot.Item("Enchanted Book", 1)),
                12, 0, false), Optional.empty(), new FixedPrices().name("BOOK", "Enchanted Book").lowestBin("BOOK", 5),
                new FossilLedger.Config("buy", "scrap", 0));
        assertTrue(missing.partial());
        assertTrue(missing.hover(20000).contains("Enchanted Book  no price"));
        assertTrue(missing.hover(20000).contains("Suspicious Scrap no price"));
        assertEquals(0, missing.profit());
    }

    @Test
    void emptyCostsOneScrap() {
        assertEquals(-10000, FossilLedger.quote(new FossilLoot.Dig(List.of(), 0, 0, true),
                Optional.empty(), prices, new FossilLedger.Config("buy", "scrap", 0)).profit());
    }

    @Test
    void npcPricesLeaveOutScrapAndDust() {
        prices.valuation(Valuation.NPC).npc("TUSK", 700);
        var dig = quote("buy", "scrap");
        assertEquals(900, dig.profit());
        assertEquals(0, dig.scrapCost());
        assertEquals(0, dig.dustCoins());
        assertFalse(dig.missingCost() || dig.missingDust());
        // The books have no NPC price.
        assertEquals("+900, some unknown", dig.net());
        assertTrue(dig.hover(0).contains("Suspicious Scrap used") && !dig.hover(0).contains("Fossil Essence"), dig.hover(0));
        prices.npc("TUSK", 0);
        var unknown = FossilLedger.quote(new FossilLoot.Dig(List.of(new FossilLoot.Item("Tusk Fossil", 1)), 12, 0, false),
                Optional.empty(), prices, new FossilLedger.Config("buy", "scrap", 0));
        assertEquals("price unknown", unknown.net());
    }
}
