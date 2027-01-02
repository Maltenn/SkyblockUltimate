package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.core.item.RecipeRegistry;
import io.github.maltenn.skyblockultimate.core.price.CraftGraph;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.*;
import org.junit.jupiter.api.Test;

class ShoppingUnlocksTest {
    private static final String PART = "BAT;0";
    private static final String SLAYER = "AATROX_BATPHONE";
    private RecipeRegistry recipes = new RecipeRegistry(Runnable::run);
    private final FixedPrices prices = new FixedPrices().name(PART, "Bat").bazaar("RAW", 2, 1);
    private final Map<String, Long> held = new HashMap<>();
    private final CraftPlanBook pages = new CraftPlanBook();
    private PlayerProgress progress = mushroom(2);
    private boolean craft;

    ShoppingUnlocksTest() {
        recipes.load(() -> List.of(make(PART, "RAW"), make("MID", PART), make("FINAL", "MID"),
                make("OTHER", PART), make(SLAYER, "RAW")));
    }

    private static Recipe make(String output, String input) {
        return new Recipe("make_" + output, output.equals(PART) ? RecipeKind.FORGE : RecipeKind.CRAFTING,
                List.of(new RecipeStack(input, 2, 0)), List.of(new RecipeStack(output, 1, 0)), 0,
                Optional.empty(), Optional.empty(), Optional.empty());
    }

    private static PlayerProgress mushroom(int tier) {
        return new PlayerProgress(Map.of("Mushroom", new PlayerProgress.Collection(tier, 10)), Set.of(), Map.of());
    }

    private ShoppingListPlan.Inputs inputs() {
        return new ShoppingListPlan.Inputs(recipes, prices, new CraftGraph(recipes, prices),
                key -> new CraftPlanner.Stock(held.getOrDefault(key, 0L), "", ""), false, 6,
                key -> "", craft, ForgeTime.NORMAL, new CraftAccess(progress, pages));
    }

    private ShoppingListPlan plan(String... ids) {
        return inputs().plan(new ShoppingListBook(Arrays.stream(ids).map(key -> new ShoppingListBook.Goal(key, 1)).toList(), List.of()));
    }

    @Test void onlyKnownShortfallsBlockTheForge() {
        prices.bazaar(PART, 10, 9);
        var locked = plan(PART);
        assertEquals(10, locked.cost());
        assertEquals(PART, locked.leaves().getFirst().key());
        var card = ShoppingListCard.build(locked, 6, "", "");
        assertTrue(card.normal().toString().contains("Locked · Mushroom III"));
        assertFalse(card.normal().toString().contains("Cheaper once"));
        assertTrue(card.details().toString().contains("Cheaper once unlocked: Mushroom III"));
        held.put("RAW", 2L);
        assertEquals(0, plan(PART).ready());
        assertTrue(plan(PART).targets().getFirst().details().contains("Cheaper once unlocked: Mushroom III"));
        held.clear();
        for (var open : List.of(mushroom(3), mushroom(4), PlayerProgress.NONE)) {
            progress = open;
            var result = plan(PART);
            assertEquals(4, result.cost());
            assertTrue(result.targets().getFirst().lock().isEmpty());
            assertFalse(result.targets().getFirst().details().toString().contains("Cheaper once"));
        }
        progress = new PlayerProgress(Map.of(), Set.of("Farming"), Map.of());
        assertEquals(10, plan(PART).cost());
        prices.bazaar(PART, 3, 2);
        assertFalse(plan(PART).targets().getFirst().details().toString().contains("Cheaper once"));
        assertFalse(ShoppingListCard.build(plan(PART), 6, "", "").normal().toString().contains("Locked"));
    }

    @Test void slayerAndAuction() {
        prices.lowestBin(SLAYER, 100);
        assertEquals(4, plan(SLAYER).cost());
        progress = new PlayerProgress(Map.of(), Set.of(), Map.of("Zombie", 2));
        assertEquals(100, plan(SLAYER).cost());
        progress = new PlayerProgress(Map.of(), Set.of(), Map.of("Zombie", 3));
        assertEquals(4, plan(SLAYER).cost());
    }

    private void page(boolean locked) {
        var item = new CraftPlanBook.Item("Bat", Optional.of(PART));
        pages.save(new CraftPlanBook.Saved(new CraftPlanBook.Recipe(item, 1, List.of(), locked), 1, Map.of()));
    }

    @Test void seenPagesWinBothWays() {
        prices.bazaar(PART, 10, 9);
        page(false);
        assertEquals(4, plan(PART).cost());
        progress = mushroom(3);
        page(true);
        assertEquals(10, plan(PART).cost());
        pages.replace("Ice", List.of(new CraftPlanUnlocks.Unlock("Bat", "Ice", "X", OptionalDouble.of(70.8), false, "", false)));
        assertEquals("Ice X · 70.8%", plan(PART).targets().getFirst().lock().orElseThrow());
    }

    @Test void shareOnlyTheShortageAndRespectAlwaysCraftAtTheRoot() {
        prices.bazaar(PART, 10, 9);
        held.put(PART, 4L);
        var result = plan("FINAL", "OTHER");
        assertEquals(1, result.ready());
        assertEquals(2, result.find(PART).units());
        assertEquals(20, result.cost());
        held.clear();
        assertEquals(6, plan("FINAL", "OTHER").find(PART).units());
        prices.bazaar("FINAL", 30, 29);
        var goal = plan("FINAL").targets().getFirst();
        assertEquals(10, goal.saving());
        assertTrue(goal.details().contains("Cheaper once unlocked: Mushroom III"));
        craft = true;
        assertEquals(4, plan("FINAL").find(PART).units());
        assertEquals(2, plan(PART).find("RAW").units());
        assertTrue(plan(PART).targets().getFirst().lock().isPresent());
    }

    @Test void noMarketKeepsMaterialsEvenWithACoinShop() {
        assertEquals(2, plan(PART).find("RAW").units());
        recipes = new RecipeRegistry(Runnable::run);
        recipes.load(() -> List.of(make(PART, "RAW"), new Recipe("shop", RecipeKind.NPC_SHOP, List.of(),
                List.of(new RecipeStack(PART, 1, 0)), 50, Optional.empty(), Optional.of("Seller"), Optional.empty())));
        assertEquals(50, plan(PART).cost());
        assertEquals(ShoppingListPrice.Route.SHOP, plan(PART).find(PART).price().route());
        prices.bazaar(PART, 10, 9).valuation(Valuation.NPC);
        assertEquals(2, plan(PART).find("RAW").units());
        held.put("RAW", 2L);
        var result = plan(PART);
        assertEquals(0, result.ready());
        var card = ShoppingListCard.build(result, 6, "", "");
        assertFalse(card.normal().toString().contains("Ready"));
        assertFalse(card.details().toString().contains("Ready"));
    }

    @Test void lockedPartCannotBeForgeFirstInANarrowPanel() {
        held.put("RAW", 4L);
        var list = plan("MID");
        assertEquals(0, list.ready());
        var menu = new Menu("unknown", "Mid Recipe", Optional.empty(), 54, List.of(
                slot(23, "Crafting Table", null), slot(25, "Mid", "MID"), slot(32, "Supercraft", null)));
        var panel = new ShoppingListPanel(inputs(), list).draw(menu, true, 1, false, Element.EMPTY);
        assertFalse(panel.toString().contains("Forge first"));
        assertTrue(panel.toString().contains("Locked · Mushroom III"));
        var layout = new ElementLayout(new FixedWidthMeasurer()).forNarrowPanels();
        var node = layout.layout(panel, Constraints.loose(120, 500));
        assertTrue(node.width() <= 120 && node.height() > 0);
    }

    private static MenuItem slot(int slot, String name, String id) {
        return new MenuItem(slot, "minecraft:paper", Optional.ofNullable(id), 1, name, List.of(), false);
    }
}
