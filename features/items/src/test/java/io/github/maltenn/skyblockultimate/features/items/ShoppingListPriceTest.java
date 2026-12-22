package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;

class ShoppingListPriceTest {
    @Test void bidsFallbackAndBins() {
        var f = new ShoppingListPlanTest();
        var prices = f.prices;
        var fallback = ShoppingListPrice.read(prices, f.recipes, "WHEAT");
        assertTrue(fallback.approximate());
        assertEquals(1.1, fallback.order());
        prices.bazaarBook("WHEAT", new BazaarBook(List.of(new BazaarBook.Level(1.5, 100, 1)),
                List.of(), 0, 0, Instant.EPOCH));
        var bid = ShoppingListPrice.read(prices, f.recipes, "WHEAT");
        assertEquals(2, bid.instant());
        assertEquals(1.6, bid.order());
        assertFalse(bid.approximate());
        prices.lowestBin("SWORD", 200);
        assertEquals(200, ShoppingListPrice.read(prices, f.recipes, "SWORD").order());
        prices.cleanBin("SWORD", 180, 4);
        assertEquals(180, ShoppingListPrice.read(prices, f.recipes, "SWORD").instant());
    }
}
