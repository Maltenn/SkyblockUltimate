package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.List;
import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.items.TradeSlotsTest.*;
import static org.junit.jupiter.api.Assertions.*;

class TradeQuoteTest {
    private final FixedPrices prices = new FixedPrices().bazaar("A", 20, 10).npc("C", 12);

    @Test
    void stacksCoinsMissingAndNpc() {
        var menu = menu(slot(0, "A", "A"), slot(1, null, "1.5M coins", "(1,500,001)"),
                slot(2, null, "button", "777"), slot(5, "B", "Rare"), slot(6, "C", "Cheap"),
                slot(8, null, "12k Coins"), slot(36, null, "3B coins"));
        var q = TradeQuote.of(menu, List.of(item("A", "A", 64), item("B", "Rare", 2), item("C", "Cheap", 1)), prices, null);
        assertEquals(640, q.you().total());
        assertFalse(q.you().entries().getFirst().upgraded());
        assertEquals(1500001, q.you().coins());
        assertEquals(12000, q.them().coins());
        assertEquals(12, q.them().total());
        assertEquals(1, q.them().npcOnly());
        assertEquals(1, q.unpriced());
        assertEquals(List.of("Rare"), q.them().unpricedNames());
        assertEquals("12k+", q.them().display());
        assertEquals(-1488629, q.net());
        assertEquals(q.net() * 100 / 1500641, q.percent().orElseThrow());
        var reverse = new TradeQuote(q.them(), q.you(), false);
        assertEquals(-q.net(), reverse.net());
        assertEquals(reverse.net() * 100 / 12012, reverse.percent().orElseThrow());
        assertTrue(TradeQuote.of(menu(slot(7, null, "1.5M coins")), List.of(), prices, null).percent().isEmpty());
    }

    @Test
    void upgradesAndHistory() {
        prices.lowestBin("SWORD", 70).averageBin("SWORD", 20, 100)
                .bazaar("RECOMBOBULATOR_3000", 21, 20).bazaar("HOT_POTATO_BOOK", 6, 5)
                .bazaar("ENCHANTMENT_SHARPNESS_5", 11, 10);
        var sword = ItemReader.read(ItemReader.parseJson("""
                {"id":"SWORD","rarity_upgrades":1,"hot_potato_count":2,"enchantments":{"sharpness":5}}
                """), "Sword", List.of(), 1).orElseThrow();
        var side = TradeQuote.of(menu(slot(0, "SWORD", "Sword")), List.of(sword), prices, null).you();
        // Bazaar instant buy at the resale shares: 21 * 80 % + 2 * 6 * 60 % + 11 * 80 %.
        assertEquals(70 + 16.8 + 7.2 + 8.8, side.total(), 1e-9);
        assertEquals(ItemValue.estimate(sword, prices, (ItemUpgrades) null).orElseThrow(), side.total());
        assertTrue(side.entries().getFirst().upgraded());
        assertEquals(1, side.suspicious().size());
        prices.lowestBin("SWORD", 129);
        var moved = TradeQuote.of(menu(slot(1, "SWORD", "Sword")), List.of(sword), prices, null).you();
        assertEquals(TradeQuote.signature(side), TradeQuote.signature(moved));
        assertTrue(moved.suspicious().isEmpty());
        prices.lowestBin("SWORD", 140).lowestBin("D", 500);
        var high = TradeQuote.of(menu(slot(2, "SWORD", "Sword"), slot(3, "D", "D")),
                List.of(sword, item("D", "D", 1)), prices, null).you();
        assertEquals(1, high.suspicious().size());
        assertEquals(40, high.suspicious().getFirst().deviation(prices));
    }

    @Test
    void lumpSumDoesNotNeedACoinDisplayName() {
        var menu = menu(slot(1, null, "Offer", "Lump-sum amount", " (1,000)"), slot(2, null, "Other", "777"));
        assertEquals(1000, TradeQuote.of(menu, List.of(), prices, null).you().coins());
    }
}
