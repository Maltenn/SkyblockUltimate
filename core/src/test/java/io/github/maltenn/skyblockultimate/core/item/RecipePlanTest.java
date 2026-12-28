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

    /** Ironman has no price for anything: 60 Wheat are 60 Wheat then, not 7 Hay Bales that nobody sells. */
    @Test void withoutPricesNothingIsTakenOutOfItsBlock() {
        recipes.loadBundled();
        assertEquals(Map.of("WHEAT", 60L), RecipePlan.plan(recipes, "WHEAT", 60, Map.of(), k -> -1, 6).rawMissing());
        assertEquals(Map.of("WHEAT", 60L),
                RecipePlan.plan(recipes, "ENCHANTED_BREAD", 1, Map.of(), k -> -1, 6).rawMissing());
        assertEquals(Map.of("DIAMOND", 160L), RecipePlan.plan(recipes, "DIAMOND", 160, Map.of(), k -> -1, 6).rawMissing());
        // Bales that are held are still opened.
        var held = RecipePlan.plan(recipes, "WHEAT", 60, Map.of("HAY_BLOCK", 7L), k -> -1, 6);
        assertTrue(held.rawMissing().isEmpty());
        assertEquals(Map.of("HAY_BLOCK", 7L), held.reserved());
        // And with prices the cheaper way wins as before.
        var cheaper = RecipePlan.plan(recipes, "WHEAT", 60, Map.of(), k -> k.equals("HAY_BLOCK") ? 9 : 2, 6);
        assertEquals(Map.of("HAY_BLOCK", 7L), cheaper.rawMissing());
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

    private static Recipe one(String id, RecipeKind kind, long coins, String key, String part) {
        return new Recipe(id, kind, List.of(new RecipeStack(part, 1, 0)), List.of(new RecipeStack(key, 1, 0)), coins,
                Optional.empty(), Optional.empty(), Optional.empty());
    }

    @Test void theCheapestCraftingRouteCountsItsCoins() {
        recipes.load(() -> List.of(one("dear", RecipeKind.CRAFTING, 50, "A", "B"), one("cheap", RecipeKind.CRAFTING, 5, "A", "C"),
                one("shop", RecipeKind.NPC_SHOP, 0, "A", "D")));
        var plan = RecipePlan.compare(recipes, "A", 2, Map.of("C", 2L), k -> k.equals("A") ? 100 : 1, 6);
        assertEquals(Map.of("cheap", 2L), plan.plan().crafts());
        assertEquals(10, plan.plan().craftCost());
        assertEquals(10, plan.productionCost());
        assertFalse(plan.plan().craftableNow(), "the parts are there, the coins are not free");
    }

    @Test void leftOversOfABatchServeTheNextPart() {
        recipes.load(() -> List.of(recipe("SHARED", 4, "RAW"), one("left", RecipeKind.CRAFTING, 0, "LEFT", "SHARED"),
                new Recipe("both", RecipeKind.CRAFTING, List.of(new RecipeStack("LEFT", 1, 0), new RecipeStack("SHARED", 3, 1)),
                        List.of(new RecipeStack("BOTH", 1, 0)), 0, Optional.empty(), Optional.empty(), Optional.empty())));
        var plan = RecipePlan.plan(recipes, "BOTH", 1, Map.of(), k -> k.equals("RAW") ? 1 : -1, 6);
        assertEquals(Map.of("SHARED", 1L, "left", 1L, "both", 1L), plan.crafts());
        assertEquals(Map.of("RAW", 3L), plan.rawMissing());
        assertEquals(3, plan.craftCost());
    }

    @Test void whatIsOwnedNeedsNoCraftAndABadCountIsRefused() {
        recipes.load(() -> List.of(recipe("A", 1, "B")));
        var plan = RecipePlan.plan(recipes, "A", 3, Map.of("A", 5L, "B", -4L), k -> 1, 6);
        assertTrue(plan.craftableNow() && plan.complete());
        assertEquals(Map.of("A", 3L), plan.reserved());
        assertEquals(Map.of("B", 3L), RecipePlan.plan(recipes, "A", 1, Map.of("B", -4L), k -> -1, 6).rawMissing());
        assertThrows(IllegalArgumentException.class, () -> RecipePlan.plan(recipes, "A", -1, Map.of(), k -> 1, 6));
    }
}
