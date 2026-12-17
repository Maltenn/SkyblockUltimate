package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.List;
import org.junit.jupiter.api.Test;

class BazaarOrdersTest {
    static SkyblockItem item(String side, String fill) {
        return ItemReader.read(ItemReader.parseJson("{\"id\":\"WHEAT\"}"), side + " Wheat",
                List.of("Order amount: 1,500x", "Price per unit: 5 coins", fill), 1).orElseThrow();
    }

    @Test
    void tintsAndText() {
        check(item("BUY", "Filled: 1.5k/1.5k (100%)"), 6, BazaarOrders.FILLED_TINT, "Filled: ready to claim");
        check(item("BUY", "Filled: 1.2k/1.5k (80%)"), 6, BazaarOrders.OUTBID_TINT, "Outbid: best buy order 6");
        check(item("SELL", ""), 4, BazaarOrders.OUTBID_TINT, "Undercut: best sell offer 4");
        check(item("BUY", ""), 5, 0, "Still the best price");
    }

    private void check(SkyblockItem item, double best, int tint, String text) {
        var prices = new FixedPrices().bazaar("WHEAT", best, best);
        var order = OrderLore.read(item).orElseThrow();
        var decoration = BazaarOrders.tint(item, order, prices);
        if (tint == 0) assertTrue(decoration.isEmpty());
        else assertEquals(SlotDecoration.highlight(tint), decoration.orElseThrow());
        assertEquals(text, BazaarOrders.lines(item, order, prices).getFirst().text());
    }
}
