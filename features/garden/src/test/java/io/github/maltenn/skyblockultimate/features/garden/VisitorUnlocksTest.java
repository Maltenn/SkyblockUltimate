package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import io.github.maltenn.skyblockultimate.core.item.RecipeRegistry;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.*;
import org.junit.jupiter.api.Test;

class VisitorUnlocksTest {
    private static final String BALE = "ENCHANTED_HAY_BALE";
    private static final String NAME = "Enchanted Hay Bale";
    private static final PlayerProgress LOW = wheat(8, 99999);
    private final RecipeRegistry recipes = new RecipeRegistry(Runnable::run);
    private final VisitorStockBook book = new VisitorStockBook();
    private final FixedPrices prices = new FixedPrices().name(BALE, NAME).bazaar(BALE, 50, 40)
            .name("BUNDLE", "Bundle").bazaar("BUNDLE", 100, 90).bazaar("WHEAT", 1, 1);

    private static PlayerProgress wheat(int tier, long amount) {
        return new PlayerProgress(Map.of("Wheat", new PlayerProgress.Collection(tier, amount)), Set.of(), Map.of());
    }

    private static Recipe recipe(String out, String in, RecipeKind kind) {
        return new Recipe(out + in + kind, kind, List.of(new RecipeStack(in, 2, 0)),
                List.of(new RecipeStack(out, 1, 0)), 0, Optional.empty(), Optional.empty(), Optional.empty());
    }

    private static Recipe craft(String out, String in) {
        return recipe(out, in, RecipeKind.CRAFTING);
    }

    private void offer(String who, String item) {
        book.read(new VisitorOffer(who, List.of(new VisitorOffer.Item(item, 1, true)), List.of(), 20));
    }

    private VisitorStockBook.Result plan(PlayerProgress progress, Map<String, Long> stock) {
        return book.calculate(stock, new SackStock(List.of()), prices, false, 0, 1, "", recipes, 6, progress);
    }

    @Test void onlyKnownShortfallsBlockAndOnlyDetailsExplainThem() {
        recipes.load(() -> List.of(craft(BALE, "WHEAT")));
        offer("Sam", NAME);
        var stock = Map.of("WHEAT", 2L);
        for (var progress : List.of(LOW, new PlayerProgress(Map.of(), Set.of("Farming"), Map.of()))) {
            var result = plan(progress, stock);
            var sam = result.visitors().get("Sam");
            assertFalse(sam.craftable());
            assertTrue(result.raw().isEmpty());
            assertEquals(50, result.cost());
            assertEquals(-1, result.craftCost());
            var panel = VisitorStockCard.panel(sam, 1);
            assertTrue(panel.toString().contains("Needs Wheat XI"));
            assertFalse(panel.toString().contains("Craft saves"));
            assertFalse(panel.toString().contains("Missing to craft"));
            assertFalse(VisitorStockCard.hud(result, 1, true).toString().contains("Needs"));
            var layout = new ElementLayout(new FixedWidthMeasurer()).forNarrowPanels();
            assertTrue(layout.layout(panel, Constraints.loose(120, 500)).width() <= 120);
        }
        prices.valuation(Valuation.NPC);
        var iron = plan(LOW, stock);
        assertTrue(iron.raw().isEmpty());
        assertFalse(iron.complete());
        assertEquals(-1, iron.craftCost());
        assertTrue(VisitorStockCard.panel(iron.visitors().get("Sam"), 1).toString().contains("Needs Wheat XI"));
        prices.valuation(Valuation.MARKET);
        for (var progress : List.of(PlayerProgress.NONE, wheat(11, 0), wheat(12, 0), wheat(8, 100000))) {
            var sam = plan(progress, stock).visitors().get("Sam");
            assertTrue(sam.craftable());
            assertFalse(VisitorStockCard.panel(sam, 1).toString().contains("Needs"));
        }
    }

    @Test void buyLockedPartOrUseItFromStockButNeverFarmThroughIt() {
        recipes.load(() -> List.of(craft(BALE, "WHEAT"), craft("BUNDLE", BALE)));
        prices.bazaar(BALE, 20, 10);
        offer("Sam", "Bundle");
        var result = plan(LOW, Map.of("WHEAT", 4L));
        assertEquals(Map.of(NAME, 2L), result.raw());
        assertEquals(40, result.craftCost());
        assertFalse(result.visitors().get("Sam").craftable());
        assertTrue(VisitorStockCard.panel(result.visitors().get("Sam"), 1).toString().contains("Needs Wheat XI"));
        var items = List.of(Map.entry("BUNDLE", 1L));
        var rates = Map.of("Wheat", 4L);
        assertTrue(FarmTime.seconds(items, new VisitorRecipes(recipes, LOW), rates).isEmpty());
        assertEquals(3600, FarmTime.seconds(items, new VisitorRecipes(recipes, wheat(11, 0)), rates).orElseThrow());
        prices.valuation(Valuation.NPC);
        var iron = plan(LOW, Map.of("WHEAT", 5L));
        assertTrue(iron.raw().isEmpty());
        assertEquals(-1, iron.craftCost());
        assertTrue(VisitorStockCard.panel(iron.visitors().get("Sam"), 1).toString().contains("Needs Wheat XI"));
        assertTrue(plan(LOW, Map.of(BALE, 2L)).visitors().get("Sam").craftable());
    }

    @Test void lockedFirstVisitorLeavesCropsForOpenAlternativeAndFinishedGoodsStillComeFirst() {
        recipes.load(() -> List.of(craft(BALE, "WHEAT"), craft("BUNDLE", BALE), craft("BUNDLE", "WHEAT")));
        offer("Sam", NAME);
        offer("Duke", "Bundle");
        book.names(Optional.of("Sam, Duke"));
        for (var mode : List.of(Valuation.MARKET, Valuation.NPC)) {
            prices.valuation(mode);
            book.pricesChanged();
            var result = plan(LOW, Map.of("WHEAT", 2L));
            assertFalse(result.visitors().get("Sam").craftable());
            var duke = result.visitors().get("Duke");
            assertTrue(duke.craftable());
            assertFalse(VisitorStockCard.panel(duke, 1).toString().contains("Needs"));
            if (mode == Valuation.NPC) assertTrue(result.raw().isEmpty());
            var finished = plan(LOW, Map.of(BALE, 2L));
            assertTrue(finished.visitors().get("Sam").ready());
            assertFalse(finished.visitors().get("Duke").craftable());
        }
    }

    @Test void ironmanCanFarmTheOtherRecipeEvenWithoutPricesOrStock() {
        recipes.load(() -> List.of(craft(BALE, "WHEAT"), craft("BUNDLE", BALE), craft("BUNDLE", "WHEAT")));
        prices.valuation(Valuation.NPC);
        offer("Sam", "Bundle");
        var result = plan(LOW, Map.of());
        assertEquals(Map.of("WHEAT", 2L), result.raw());
        assertEquals(-1, result.craftCost());
        assertFalse(VisitorStockCard.panel(result.visitors().get("Sam"), 1).toString().contains("Needs"));
    }

    @Test void slayerOnlyRestrictsCrafting() {
        String key = "AATROX_BATPHONE";
        var forge = recipe(key, "WHEAT", RecipeKind.FORGE);
        var shop = recipe(key, "WHEAT", RecipeKind.NPC_SHOP);
        recipes.load(() -> List.of(craft(key, "WHEAT"), forge, shop));
        var low = new VisitorRecipes(recipes, new PlayerProgress(Map.of(), Set.of(), Map.of("Zombie", 2)));
        assertEquals("Zombie Slayer 3", low.missing(key));
        assertEquals(List.of(forge, shop), low.producing(key));
        assertEquals(3, new VisitorRecipes(recipes, PlayerProgress.NONE).producing(key).size());
        var met = new PlayerProgress(Map.of(), Set.of(), Map.of("Zombie", 3));
        assertEquals(3, new VisitorRecipes(recipes, met).producing(key).size());
    }
}
