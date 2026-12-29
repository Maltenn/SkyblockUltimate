package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import java.util.*;
import org.junit.jupiter.api.Test;

class ShoppingListPanelTest {
    static Menu product(String item) {
        return new Menu("bazaar_item", "Farming ➜ " + item, Optional.of(item), 54, List.of());
    }

    static Menu other(String title) {
        return new Menu("unknown", title, Optional.empty(), 54, List.of());
    }

    private MenuItem slot(int number, String name, String id) {
        return new MenuItem(number, "minecraft:paper", Optional.ofNullable(id), 1, name, List.of(), false);
    }

    @Test void recipeAndProduct() {
        var f = new ShoppingListPlanTest();
        f.prices.name("WHEAT", "Wheat");
        var recipe = new Menu("unknown", "Bale Recipe", Optional.empty(), 54, List.of(
                slot(23, "Crafting Table", null), slot(25, "Bale", "BALE"), slot(32, "Supercraft", null)));
        var panel = new ShoppingListPanel(f.inputs(6), f.plan("Bale:3"));
        String first = panel.draw(recipe, true, 1, true, Element.EMPTY).toString();
        assertTrue(first.contains("×729"));
        assertTrue(first.contains("On your list: 3 left"));
        assertTrue(panel.draw(recipe, true, 2, true, Element.EMPTY).toString().contains("×1,458"));
        String product = panel.draw(product("Wheat"), true, 1, true, Element.EMPTY).toString();
        assertTrue(product.contains("Need 2,187") && product.contains("Instant buy") && product.contains("Buy order"));
        assertSame(Element.EMPTY, panel.draw(product("Carrot"), true, 1, true, Element.EMPTY));
        assertSame(Element.EMPTY, panel.draw(other("Storage"), true, 1, true, Element.EMPTY));
        var row = io.github.maltenn.skyblockultimate.api.ui.Ui.line("Add to shopping list");
        var fresh = new ShoppingListPanel(f.inputs(6), f.plan("Bale:3"));
        assertTrue(fresh.draw(recipe, true, 1, true, row).toString().contains("Add to shopping list"));
        f.held.put("BALE", 1L);
        var stocked = new ShoppingListPanel(f.inputs(6), f.plan("Bale:3"));
        assertTrue(stocked.draw(recipe, true, 1, true, Element.EMPTY).toString().contains("In stock"));
        assertSame(Element.EMPTY, new ShoppingListPanel(f.inputs(6), f.plan("")).draw(recipe, true, 1, true, Element.EMPTY));
    }

    @Test void theCachedPanelAlwaysHoldsTheRowThatAnswersToTheClick() {
        var f = new ShoppingListPlanTest();
        var recipe = new Menu("unknown", "Bale Recipe", Optional.empty(), 54, List.of(
                slot(23, "Crafting Table", null), slot(25, "Bale", "BALE"), slot(32, "Supercraft", null)));
        var panel = new ShoppingListPanel(f.inputs(6), f.plan("Bale:3"));
        var add = io.github.maltenn.skyblockultimate.api.ui.Ui.line("Add to shopping list");
        assertSame(panel.draw(recipe, true, 1, true, add), panel.draw(recipe, true, 1, true, add));
        var off = io.github.maltenn.skyblockultimate.api.ui.Ui.line("Take off shopping list");
        assertTrue(panel.draw(recipe, true, 1, true, off).toString().contains("Take off shopping list"));
    }
}
