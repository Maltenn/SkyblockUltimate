package io.github.maltenn.skyblockultimate.core.item;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class RecipePlanTest {
    private final RecipeRegistry recipes = new RecipeRegistry(Runnable::run);

    @Test void bundledWheatChainWithoutViewer() {
        recipes.loadBundled();
        assertFalse(recipes.available());
        var stock = Map.of("ENCHANTED_WHEAT", 159L, "WHEAT", 100L);
        var plan = RecipePlan.plan(recipes, "ENCHANTED_HAY_BALE", 1, stock, k -> k.equals("WHEAT") ? 1 : -1, 6);
        assertEquals(stock, plan.reserved());
        assertEquals(Map.of("WHEAT", 60L), plan.rawMissing());
        assertEquals(2, plan.crafts().size());
        assertFalse(plan.complete());
        assertFalse(plan.craftableNow());
        assertEquals(Map.of("ENCHANTED_WHEAT", 1L),
                RecipePlan.plan(recipes, "ENCHANTED_HAY_BALE", 1, stock, k -> -1, 1).rawMissing());
    }

    private Recipe recipe(String key, long output, String part) {
        return new Recipe(key, RecipeKind.CRAFTING,
                List.of(new RecipeStack(part, 2, 0), new RecipeStack(part, 1, 1)),
                List.of(new RecipeStack(key, output, 0)), 0, Optional.empty(), Optional.empty(), Optional.empty());
    }

    @Test void roundsBatchesAndReleasesStockWhenBuyingWins() {
        recipes.load(() -> List.of(recipe("A", 2, "B")));
        var stock = Map.of("B", 1L);
        var plan = RecipePlan.plan(recipes, "A", 3, stock, k -> k.equals("A") ? 10 : 2, 6);
        assertEquals(Map.of("A", 2L), plan.crafts());
        assertEquals(Map.of("B", 5L), plan.rawMissing());
        assertEquals(30, plan.buyCost());
        assertEquals(10, plan.craftCost());
        assertTrue(plan.complete());
        var buy = RecipePlan.plan(recipes, "A", 3, stock, k -> 1, 6);
        assertTrue(buy.reserved().isEmpty());
        assertEquals(Map.of("A", 3L), buy.rawMissing());
    }

    @Test void cheaperIntermediateAndStockOnlyAlternative() {
        var alternative = new Recipe("second", RecipeKind.CRAFTING, List.of(new RecipeStack("D", 1, 0)),
                List.of(new RecipeStack("A", 1, 0)), 0, Optional.empty(), Optional.empty(), Optional.empty());
        recipes.load(() -> List.of(recipe("A", 1, "B"), recipe("B", 1, "C"), alternative));
        var plan = RecipePlan.plan(recipes, "A", 1, Map.of(), k -> k.equals("A") || k.equals("D") ? 10 : 1, 6);
        assertEquals(Map.of("B", 3L), plan.rawMissing());
        var owned = RecipePlan.plan(recipes, "A", 1, Map.of("D", 1L), k -> -1, 6);
        assertTrue(owned.craftableNow());
        assertEquals(Map.of("second", 1L), owned.crafts());
        assertFalse(owned.complete());
    }

    @Test void retainsRejectedCraftPriceAndFlagsUnrepresentableBatches() {
        recipes.load(() -> List.of(recipe("A", 1, "B")));
        var result = RecipePlan.compare(recipes, "A", 2, Map.of("B", 1L), k -> 1, 6);
        assertEquals(5, result.productionCost());
        assertEquals(Map.of("A", 2L), result.plan().rawMissing());
        assertTrue(RecipePlan.compare(recipes, "A", Long.MAX_VALUE, Map.of(), k -> -1, 6).overflow());
    }

    @Test void cycleTerminates() {
        recipes.load(() -> List.of(recipe("A", 1, "B"), recipe("B", 1, "A")));
        var plan = RecipePlan.plan(recipes, "A", 1, Map.of(), k -> 1, 6);
        assertTrue(plan.crafts().isEmpty());
        assertFalse(plan.craftableNow());
    }
}
