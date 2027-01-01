package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import java.util.*;
import org.junit.jupiter.api.Test;

import io.github.maltenn.skyblockultimate.core.item.RecipeRegistry;
import io.github.maltenn.skyblockultimate.core.price.CraftGraph;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;

class ShoppingListPlanTest {
    RecipeRegistry recipes = new RecipeRegistry(Runnable::run);
    final FixedPrices prices = new FixedPrices().bazaar("WHEAT", 2, 1);
    final Map<String, Long> held = new HashMap<>();

    ShoppingListPlanTest() {
        recipes.load(() -> List.of(recipe("BALE", "HAY", 9), recipe("HAY", "WHEAT", 81),
                recipe("BREAD", "WHEAT", 3), recipe("A", "B", 1), recipe("B", "A", 1),
                recipe("HUGE", "RAW", 10_000_000_000L), recipe("FORGED", "RAW", 1)));
    }

    private Recipe recipe(String output, String input, long n) {
        return new Recipe("make_" + output, output.equals("FORGED") ? RecipeKind.FORGE : RecipeKind.CRAFTING,
                List.of(new RecipeStack(input, n, 0)), List.of(new RecipeStack(output, 1, 0)), 0,
                output.equals("FORGED") ? Optional.of(java.time.Duration.ofMinutes(450)) : Optional.empty(), Optional.empty(), Optional.empty());
    }

    ShoppingListPlan.Inputs inputs(int depth) {
        return new ShoppingListPlan.Inputs(recipes, prices, new CraftGraph(recipes, prices),
                k -> new CraftPlanner.Stock(held.getOrDefault(k, 0L), "", ""), false, depth);
    }

    ShoppingListPlan plan(String text) {
        return inputs(6).plan(ShoppingListBook.resolve(text, prices, recipes));
    }

    @Test void shareInListOrder() {
        assertEquals(729, plan("Bale").find("WHEAT").units());
        held.put("WHEAT", 500L);
        assertEquals(229, plan("Bale").units());
        var both = plan("Bread; Bale");
        assertTrue(both.targets().getFirst().ready());
        assertFalse(both.targets().getFirst().done());
        assertEquals(232, both.units());
        assertEquals(500.0 / 732, both.progress());
        assertTrue(plan("Bale; Bread").targets().getLast().plan().reserved().isEmpty());
    }

    @Test void buyFinishedWithUpgrades() {
        // 9 * 81 wheat at 2 = 1458 to craft, versus 2000 bare or 100 upgraded.
        prices.cleanBin("BALE", 2000, 1).lowestBin("BALE", 100);
        var plan = plan("Bale");
        assertEquals(100, plan.cost());
        assertEquals(1358, plan.targets().getFirst().saving());
    }

    @Test void cheapestBranchAndRootComparison() {
        prices.bazaar("HAY", 160, 120);
        assertEquals(9, plan("Bale").find("HAY").units());
        prices.bazaar("HAY", 200, 120);
        assertEquals(729, plan("Bale").find("WHEAT").units());
        prices.bazaar("BALE", 1000, 900);
        var result = plan("Bale");
        assertEquals(458, result.targets().getFirst().saving());
        assertEquals(1000, result.cost());
        assertTrue(ShoppingListCard.build(result, 6, "", "").details().toString().contains("Buy it finished · saves 458"));
    }

    @Test void remembersWhereStorageHoldsSome() {
        var pages = List.of(page("backpack", 3, "WHEAT", 64), page("ender_chest", 1, "WHEAT", 10), page("backpack", 1, "OTHER", 5));
        assertEquals("64 in Backpack 3 · 10 elsewhere", ShoppingList.stored(pages, "WHEAT"));
        assertEquals("5 in Backpack 1", ShoppingList.stored(pages, "OTHER"));
        assertEquals("", ShoppingList.stored(pages, "NONE"));
        assertEquals("Personal Vault", StorageLayout.place("personal_vault", 1));
        assertEquals("Ender Chest 2", StorageLayout.place("ender_chest", 2));
    }

    private static io.github.maltenn.skyblockultimate.api.item.StorageStock.Page page(String kind, int number, String key, int count) {
        return new io.github.maltenn.skyblockultimate.api.item.StorageStock.Page(kind, number, 0, List.of(
                new io.github.maltenn.skyblockultimate.api.item.StorageStock.Entry(key, Optional.empty(), key, count, false)));
    }

    @Test void unknownForgeAndGather() {
        var result = plan("Forged; Raw");
        assertEquals(2, result.find("RAW").units(), "the Forge recipe's own materials");
        assertTrue(result.targets().getFirst().details().contains("Forge 1× Forged · 7h 30m"),
                result.targets().getFirst().details().toString());
        var fast = new ShoppingListPlan.Inputs(recipes, prices, new CraftGraph(recipes, prices),
                inputs(6).stock(), false, 6, key -> "", false, new ForgeTime(20, false))
                .plan(ShoppingListBook.resolve("Forged", prices, recipes));
        assertTrue(fast.targets().getFirst().details().contains("Forge 1× Forged · 5h 15m"));
        var flat = inputs(0).plan(ShoppingListBook.resolve("Forged", prices, recipes));
        assertEquals(ShoppingListPrice.Route.FORGE, flat.find("FORGED").price().route());
        assertEquals(ShoppingListPrice.Route.GATHER, result.find("RAW").price().route());
        assertEquals(-1, result.cost());
        assertTrue(ShoppingListCard.build(result, 6, "", "").details().toString().contains("No price"));
    }

    @Test void orderModeChangesTheBranchAndPricesTheSameBasketBothWays() {
        prices.bazaar("HAY", 200, 50);
        var input = new ShoppingListPlan.Inputs(recipes, prices, new CraftGraph(recipes, prices),
                inputs(6).stock(), true, 6);
        var result = input.plan(ShoppingListBook.resolve("Bale", prices, recipes));
        assertEquals(9, result.find("HAY").units());
        assertEquals(450.9, result.cost(), 0.001);
        assertEquals(1800, result.instant());
        assertTrue(ShoppingListCard.build(result, 6, "", "").details().toString().contains("Buy orders save"));
    }

    @Test void alwaysCraftTakesTheRecipeWhereBuyingIsCheaper() {
        prices.bazaar("HAY", 160, 120);
        prices.bazaar("BALE", 1000, 900);
        var book = ShoppingListBook.resolve("Bale; Raw", prices, recipes);
        assertEquals(1, inputs(6).plan(book).find("BALE").units());
        var craft = new ShoppingListPlan.Inputs(recipes, prices, new CraftGraph(recipes, prices),
                inputs(6).stock(), false, 6, key -> "", true, ForgeTime.NORMAL).plan(book);
        assertEquals(729, craft.find("WHEAT").units());
        assertEquals(1, craft.find("RAW").units());
        assertNull(craft.find("BALE"));
    }

    @Test void npcDepthCyclesAndOverflow() {
        prices.valuation(Valuation.NPC);
        assertEquals(-1, plan("Bale").cost());
        assertEquals(729, plan("Bale").units());
        assertEquals(9, inputs(1).plan(ShoppingListBook.resolve("Bale", prices, recipes)).find("HAY").units());
        assertEquals(1, plan("A").units());
        assertEquals(List.of("Huge: amount too large"), plan("Huge:1b").errors());
        assertEquals(729_000_000_000L, plan("Bale:1b").units());
    }
}
