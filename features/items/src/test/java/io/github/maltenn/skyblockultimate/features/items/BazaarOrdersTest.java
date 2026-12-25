package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class BazaarOrdersTest {
    static SkyblockItem item(String side, String fill) {
        return ItemReader.read(ItemReader.parseJson("{\"id\":\"WHEAT\"}"), side + " Wheat",
                List.of("Order amount: 1,500x", "Price per unit: 5 coins", fill), 1).orElseThrow();
    }

    @Test
    void tintsAndText() {
        check(item("BUY", "Filled: 1.5k/1.5k (100%)"), 6, BazaarOrders.FILLED, "Filled: ready to claim");
        check(item("BUY", "Filled: 1.2k/1.5k (80%)"), 6, BazaarOrders.OUTBID, "Outbid: best buy order 6");
        check(item("SELL", ""), 4, BazaarOrders.OUTBID, "Undercut: best sell offer 4");
        check(item("BUY", ""), 5, Optional.empty(), "Still the best price");
    }

    private void check(SkyblockItem item, double best, Optional<SlotDecoration> mark, String text) {
        var prices = new FixedPrices().bazaar("WHEAT", best, best);
        var order = OrderLore.read(item).orElseThrow();
        var decoration = BazaarOrders.tint(item, order, prices);
        assertEquals(mark, decoration);
        assertEquals(text, BazaarOrders.lines(item, order, prices).getFirst().text());
    }

    /** The order icon of a book only says ENCHANTED_BOOK, so its name decides the product. */
    @Test
    void booksAndShardsGoByTheirName() {
        var lore = List.of("Order amount: 4x", "Price per unit: 5 coins");
        var prices = new FixedPrices().bazaar("ENCHANTMENT_ULTIMATE_WISE_5", 9, 6).bazaar("SHARD_SEA_ARCHER", 9, 6);
        for (var row : List.of(new String[] {"ENCHANTED_BOOK", "BUY Ultimate Wise V"},
                new String[] {"ATTRIBUTE_SHARD", "BUY Bogged Shard"})) {
            var item = ItemReader.read(ItemReader.parseJson("{\"id\":\"" + row[0] + "\"}"), row[1], lore, 1).orElseThrow();
            var order = OrderLore.read(item).orElseThrow();
            assertEquals(Optional.empty(), order.skyblockId());
            assertEquals(BazaarOrders.OUTBID, BazaarOrders.tint(item, order, prices), row[1]);
        }
    }
}
