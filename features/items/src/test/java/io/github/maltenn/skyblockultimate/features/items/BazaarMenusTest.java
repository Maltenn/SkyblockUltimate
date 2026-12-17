package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.features.items.BazaarMenus.Page;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class BazaarMenusTest {
    static Menu menu(String title, MenuItem... items) {
        boolean arrow = title.contains(" ➜ ");
        return new Menu(arrow ? "bazaar_item" : Menu.UNKNOWN, title,
                arrow ? Optional.of(title.split(" ➜ ")[1]) : Optional.empty(), 36, List.of(items));
    }

    static MenuItem button(String name, String... lore) {
        return new MenuItem(11, "paper", Optional.empty(), 1, name, List.of(lore));
    }

    @Test
    void titlesTakePrecedenceOverGenericType() {
        var view = BazaarMenus.view(menu("Wheat ➜ Instant Buy"));
        assertEquals(Page.INSTANT, view.page());
        assertEquals("Wheat", view.product().orElseThrow());
        assertEquals(Page.PRODUCT, BazaarMenus.view(menu("Farming ➜ Wheat")).page());
        assertEquals(Page.ORDER_AMOUNT, BazaarMenus.view(menu("How many do you want?")).page());
        assertEquals(Page.ORDER_PRICE, BazaarMenus.view(menu("How much do you want to pay?")).page());
        assertEquals(Page.NONE, BazaarMenus.view(menu("Chest")).page());
    }

    @Test
    void depthBeatsOneAndUnitPriceIsNotTheTotal() {
        var buy = BazaarMenus.instant(menu("Wheat ➜ Instant Buy",
                button("Buy one", "Amount: 1", "Price: 2 coins"), button("Buy a stack", "16x"),
                button("Fill my inventory!", "2,240x", "Price per unit: 5.5 coins", "12,345.6 coins")));
        assertEquals(2240, buy.space().orElseThrow());
        assertEquals(12345.6 / 2240, buy.price().orElseThrow());
        assertEquals(16, buy.stack());
        assertEquals(71680, BazaarMenus.cap(menu("How many do you want?",
                button("Custom Amount", "Buy up to 71,680x."))).orElseThrow());
    }

    @Test
    void badLoreIsAbsent() {
        var menu = menu("Wheat ➜ Instant Buy",
                button("Fill my inventory!", "Amount: 99999999999999999999x", "Total: , coins"),
                button("Custom Amount", "Buy up to ,x."));
        assertTrue(BazaarMenus.instant(menu).space().isEmpty());
        assertTrue(BazaarMenus.instant(menu).price().isEmpty());
        assertTrue(BazaarMenus.cap(menu).isEmpty());
    }
}
