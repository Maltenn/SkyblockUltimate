package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;

import static io.github.maltenn.skyblockultimate.features.items.ShoppingListPanelTest.*;

class ShoppingListSignTest {
    private long time;
    private final ShoppingListSign sign = new ShoppingListSign(() -> Instant.ofEpochMilli(time));
    private final ShoppingListPlanTest f = new ShoppingListPlanTest();

    private void open(String name) {
        sign.menu(product(name), f.prices);
        sign.menu(other("How many do you want?"), f.prices);
    }

    @Test void listedRecentAmountOnly() {
        f.prices.name("WHEAT", "Wheat").name("HAY", "Hay");
        sign.update(f.plan("Bale"), true);
        open("Wheat");
        assertEquals(new SignSuggestions.Suggestion("729", "List"), sign.suggest(List.of()).orElseThrow());
        assertTrue(sign.suggest(List.of("Enter price")).isEmpty());
        open("Wheat");
        time = 60_001;
        assertTrue(sign.suggest(List.of()).isEmpty());
        open("Hay");
        assertTrue(sign.suggest(List.of()).isEmpty());
        open("Wheat");
        sign.menu(other("Storage"), f.prices);
        sign.menu(other("How many do you want?"), f.prices);
        assertTrue(sign.suggest(List.of()).isEmpty());
        sign.update(f.plan("Bale:1000"), true);
        open("Wheat");
        assertEquals("71680", sign.suggest(List.of()).orElseThrow().text());
        sign.menu(other("Wheat ➜ Instant Buy"), f.prices);
        assertTrue(sign.suggest(List.of()).isPresent());
        sign.update(f.plan("Bale"), false);
        open("Wheat");
        assertTrue(sign.suggest(List.of()).isEmpty());
    }

    @Test void unstackableCap() {
        f.prices.name("ENCHANTMENT_TEST", "Book").bazaar("ENCHANTMENT_TEST", 5, 3);
        sign.update(f.plan("Book:400"), true);
        open("Book");
        assertEquals("256", sign.suggest(List.of()).orElseThrow().text());
    }
}
