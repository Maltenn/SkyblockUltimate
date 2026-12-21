package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.features.items.DepthBook.Level;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class TopOrdersReaderTest {
    // Made-up lore pending a recording.
    @Test void sidesAndSorting() {
        var buy = new MenuItem(10, "paper", Optional.empty(), 1, "Create Buy Order",
                List.of("Top orders", "4 coins | 56x in 1 order", "5.1 coins - 1,210x in 4 orders"));
        var sell = new MenuItem(11, "paper", Optional.empty(), 1, "Create Sell Offer",
                List.of("10 coins | 65x in 3 offers", "9.7 coins each · 1.5kx from 2 offers"));
        var menu = new Menu("bazaar_item", "Farming ➜ Wheat", Optional.of("Wheat"), 36, List.of(buy, sell));
        var bids = TopOrdersReader.read(menu, "W", true, 10).orElseThrow();
        assertEquals(List.of(new Level(5.1, 1210, 4), new Level(4, 56, 1)), bids.levels());
        var asks = TopOrdersReader.read(menu, "W", false, 11).orElseThrow();
        assertEquals(List.of(new Level(9.7, 1500, 2), new Level(10, 65, 3)), asks.levels());
        // Skyblocker BazaarOrderTracker form: "- <price> coins each | <amount>x in <n> orders".
        var live = new MenuItem(10, "paper", Optional.empty(), 1, "Create Buy Order",
                List.of("- 1,023.4 coins each | 2,140x in 8 orders", "- 5.1 coins each | 64x from 1 offer"));
        var liveMenu = new Menu("bazaar_item", "Farming ➜ Wheat", Optional.of("Wheat"), 36, List.of(live));
        assertEquals(2, TopOrdersReader.read(liveMenu, "W", true, 13).orElseThrow().levels().size());
        assertTrue(TopOrdersReader.read(liveMenu, "W", false, 13).isEmpty());
        var bad = new MenuItem(10, "paper", Optional.empty(), 1, "Create Buy Order", List.of("Price: 5 coins"));
        assertTrue(TopOrdersReader.read(new Menu("bazaar_item", "", Optional.empty(), 36, List.of(bad)),
                "W", true, 12).isEmpty());
    }
}
