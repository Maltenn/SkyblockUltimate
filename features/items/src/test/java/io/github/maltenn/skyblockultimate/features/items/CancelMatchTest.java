package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.BazaarMenusTest.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import org.junit.jupiter.api.Test;

class CancelMatchTest {
    private final CancelMatch match = new CancelMatch();
    private final MenuItem wheat = buy("Wheat", "5.1");
    private final MenuItem coal = buy("Coal", "5.1");

    private static MenuItem buy(String product, String price) {
        return button("BUY " + product, "Order amount: 64x", "Price per unit: " + price + " coins");
    }

    private void options(long amount) {
        match.menu(menu("Order options", button("Cancel Order", amount + "x missing items.")), 1);
    }

    @Test
    void requiresFreshOptionsAndSnapshot() {
        options(64);
        assertTrue(match.buy(326.4, 2).isEmpty());
        match.menu(menu("Your Bazaar Orders", wheat), 0);
        options(64);
        assertTrue(match.buy(326.4, 60002).isEmpty());
        options(64);
        assertTrue(match.buy(500, 3).isEmpty());
        options(64);
        assertEquals(5.1, match.buy(326, 3).orElseThrow().price().orElseThrow());
        assertTrue(match.buy(326, 4).isEmpty());
    }

    @Test
    void refundAndIdenticalOrders() {
        match.menu(menu("Co-op Bazaar Orders", wheat, wheat, buy("Coal", "6")), 0);
        options(64);
        assertEquals("Wheat", match.buy(326.4, 3).orElseThrow().product());
        match.menu(menu("Your Bazaar Orders", button("BUY Wheat", "Order amount: 64x")), 0);
        options(64);
        assertEquals(5.1, match.buy(326, 2).orElseThrow().price().orElseThrow());
    }

    @Test
    void countDuplicatesAndGiveUpAfterOneList() {
        for (int scenario = 0; scenario < 3; scenario++) {
            match.menu(menu("Your Bazaar Orders", wheat, wheat, coal), 0);
            options(64);
            assertTrue(match.buy(326.4, 2).isEmpty());
            assertTrue(match.menu(menu("Your Bazaar Orders"), 3).isEmpty());
            if (scenario == 0) {
                assertEquals("Wheat", match.menu(menu("Your Bazaar Orders", wheat, coal), 4).orElseThrow().product());
            } else {
                var next = scenario == 1 ? menu("Your Bazaar Orders", coal) : menu("Your Bazaar Orders", wheat, coal);
                assertTrue(match.menu(next, scenario == 1 ? 4 : 60003).isEmpty());
                assertTrue(match.menu(menu("Your Bazaar Orders", wheat, coal), 5).isEmpty());
            }
        }
    }

    @Test
    void abbreviatedFill() {
        match.menu(menu("Your Bazaar Orders", button("BUY Wheat", "Order amount: 1,500x",
                "Filled: 1.2k/1.5k (80%)", "Price per unit: 5 coins")), 0);
        options(351);
        assertTrue(match.buy(1755, 2).isEmpty());
        options(327);
        assertEquals(327, match.buy(1635, 2).orElseThrow().amount());
    }

    @Test
    void sellPriceRequiresAgreement() {
        assertTrue(match.sell("Clay", 64, 1).orElseThrow().price().isEmpty());
        var clay = button("SELL Clay", "Offer amount: 64x", "Price per unit: 5 coins");
        match.menu(menu("Your Bazaar Orders", clay, wheat), 0);
        assertEquals(5, match.sell("Clay", 64, 1).orElseThrow().price().orElseThrow());
        match.menu(menu("Your Bazaar Orders", clay,
                button("SELL Clay", "Offer amount: 64x", "Price per unit: 6 coins")), 0);
        assertTrue(match.sell("Clay", 64, 1).orElseThrow().price().isEmpty());
    }
}
