package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;

class ShoppingListPriceTest {
    @Test void purchaseUsesOnlyRealOffersForThatKey() {
        var f = new ShoppingListPlanTest();
        var prices = f.prices;
        assertTrue(prices.purchaseBin("X").isEmpty());
        prices.cleanBin("X", 80, 1);
        assertEquals(80, ShoppingListPrice.read(prices, f.recipes, "X").instant());
        assertEquals(80, prices.lowestBin("X", 80).purchaseBin("X").orElseThrow());
        for (double bad : new double[]{0, -1, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY}) {
            prices.lowestBin("X", bad).cleanBin("X", 80, 1);
            assertEquals(80, prices.purchaseBin("X").orElseThrow());
            assertTrue(prices.cleanBin("X", bad, 1).purchaseBin("X").isEmpty());
            assertEquals(50, prices.lowestBin("X", 50).purchaseBin("X").orElseThrow());
        }
        for (String key : List.of("LION;4+100", "NEW_YEAR_CAKE;442", "POTION_SPEED;3", "SNOW_RUNE;2")) {
            prices.lowestBin(key.substring(0, key.length() - 1) + "1", 1).cleanBin(key, 90, 1);
            assertEquals(90, prices.purchaseBin(key).orElseThrow());
        }
    }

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
