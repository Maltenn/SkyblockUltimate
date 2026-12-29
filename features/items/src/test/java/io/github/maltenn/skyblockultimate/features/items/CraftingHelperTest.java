package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.core.item.RecipeRegistry;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class CraftingHelperTest {
    private static final String PROFILE = "12345678-1234-1234-1234-123456789abc";
    private static final RecipeStack GEM = new RecipeStack("GEM", 64, 0);
    private static final RecipeStack MORE = new RecipeStack("GEM", 64, 8);

    private static Recipe row(String key, RecipeStack... parts) {
        return new Recipe(key, RecipeKind.CRAFTING, List.of(parts), List.of(new RecipeStack(key, 1, 0)),
                0, Optional.empty(), Optional.empty(), Optional.empty());
    }

    @Test void allCellStatesAndVariants() {
        var grid = new CraftGrid(false, Map.of(0, GEM, 8, new RecipeStack("GEM", 12, 8)));
        assertEquals(CraftGrid.State.EMPTY, grid.cell(4, null).state());
        assertNull(CraftingHelper.guide(grid.cell(4, null), null));
        assertEquals(CraftGrid.State.EXTRA, grid.cell(0, null).state());
        assertEquals(CraftGrid.State.RIGHT, grid.cell(0, GEM).state());
        assertEquals(CraftGrid.State.RIGHT, grid.cell(0, new RecipeStack("GEM", 1, 0)).state());
        assertEquals(new CraftGrid.Cell(CraftGrid.State.SHORT, 52), grid.cell(8, MORE));
        assertEquals("+52", CraftingHelper.guide(grid.cell(8, MORE), MORE).mark().text().orElseThrow());
        var enchanted = new RecipeStack("ENCHANTED_GEM", 2, 0);
        assertEquals(new CraftGrid.Cell(CraftGrid.State.WRONG, 2), grid.cell(0, enchanted));
        assertEquals(new CraftGrid.Cell(CraftGrid.State.MISSING, 2), grid.cell(1, enchanted));
        assertEquals("ENCHANTED_GEM", CraftingHelper.guide(grid.cell(1, enchanted), enchanted).picture());
    }

    @Test void indexedAmbiguityChangesOnlyWithGridOrCatalogue() {
        var recipes = new RecipeRegistry(Runnable::run);
        var matcher = new CraftGrid.Matcher();
        var grid = new CraftGrid(false, Map.of(0, GEM));
        assertTrue(matcher.matches(grid, recipes).isEmpty());
        var a = row("A", GEM, MORE);
        var b = row("B", GEM, new RecipeStack("ENCHANTED_GEM", 1, 4));
        recipes.load(() -> List.of(a, b));
        var both = matcher.matches(grid, recipes);
        assertEquals(List.of(a, b), both);
        assertSame(both, matcher.matches(new CraftGrid(false, Map.of(0, GEM)), recipes));
        assertEquals(List.of(a), matcher.matches(new CraftGrid(false, Map.of(0, GEM, 8, MORE)), recipes));
        assertTrue(matcher.matches(new CraftGrid(false, Map.of(4, GEM)), recipes).isEmpty());
        assertTrue(matcher.matches(new CraftGrid(false, Map.of()), recipes).isEmpty());
    }

    @Test void repeatedIngredientsKeepTheirSlots() {
        var recipes = new RecipeRegistry(Runnable::run);
        var plus = row("PLUS", new RecipeStack("GEM", 32, 1), new RecipeStack("GEM", 32, 3),
                new RecipeStack("GEM", 32, 4), new RecipeStack("GEM", 32, 5), new RecipeStack("GEM", 32, 7));
        recipes.load(() -> List.of(plus));
        var grid = new CraftGrid(true, Map.of(1, new RecipeStack("GEM", 3, 1)));
        assertEquals(List.of(plus), new CraftGrid.Matcher().matches(grid, recipes));
        assertEquals(29, grid.cell(1, plus.inputs().getFirst()).left());
        assertEquals(List.of(11,12,13,20,21,22,29,30,31),
                java.util.stream.IntStream.range(0, 9).map(grid::slot).boxed().toList());
        assertEquals(24, grid.result());
        assertEquals(23, new CraftGrid(false, Map.of()).result());
    }

    private ReplayHarness game;
    private long now;
    private Menu menu;

    private void start(Path dir) {
        var module = new GeneratedModule().modules().getFirst();
        var selected = module.features().stream().filter(f -> Set.of("items.crafting_helper",
                "items.quick_craft", "items.shopping_list").contains(f.id().value())).toList();
        game = ReplayHarness.withServices(dir, () -> Instant.ofEpochMilli(now),
                new ModuleDescriptor(module.id(), module.dependsOn(), selected));
        game.warp("mini1A", "hub", "Apple", PROFILE);
    }

    private String show(SlotItem... slots) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Craft Item"), 54));
        game.accept(new Facts.MenuContents(1, List.of(slots)));
        menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        var panels = game.services().menuPanels();
        panels.refresh();
        panels.update(new MenuContents(Optional.of(menu), List.of()), Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(100, 55);
        panels.drawList().replay(canvas);
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        return canvas.toString();
    }

    private void pick() {
        var recipe = game.services().recipes().producing("HYPERION").getFirst();
        CraftChoices.SESSION.of(game.session().values()).select(recipe, now);
    }

    private Optional<SlotOverlays.Guide> mark(int slot) {
        return game.services().slotOverlays().guide(slot, menu);
    }

    @Test void tripWarpExpiryAndOff(@TempDir Path dir) {
        start(dir);
        assertFalse(show().contains("Clear guide"));
        pick();
        assertTrue(show().contains("Clear guide"));
        assertEquals("NECRON_BLADE", mark(20).orElseThrow().picture());
        assertTrue(mark(16).isEmpty());
        game.accept(new Facts.MenuClosed(1));
        now += 120_000;
        game.warp("mini2A", "hub", "Apple", PROFILE);
        show();
        assertTrue(mark(10).isPresent());
        game.accept(new Facts.MenuClosed(1));
        now += 301_000;
        show();
        assertTrue(mark(10).isEmpty());
        pick();
        game.kernel().settings().set(CraftChoices.ENABLED, false);
        game.kernel().features().refresh();
        assertFalse(show().contains("Clear guide"));
        assertTrue(mark(10).isEmpty());
    }

    @Test void sacksDoNotFundCraftsAndProfilePricesApply(@TempDir Path dir) {
        start(dir);
        pick();
        String key = "GIANT_FRAGMENT_LASER";
        game.prices().valuation(Valuation.NPC).npc(key, 10).npc("NECRON_BLADE", 100).npc("HYPERION", 300);
        game.session().values().publish(SackStock.STOCK).set(new SackStock(List.of(
                new SackStock.Entry("Fragment", Optional.of(key), 100, true, 0))));
        var blade = new SlotItem(20, "minecraft:iron_sword", "NECRON_BLADE", 1, GameText.of("Blade"), List.of());
        String first = show(blade);
        assertTrue(first.contains("Sacks 100") && first.contains("Need 8"), first);
        assertTrue(first.contains("180 / 300"), first);
        assertFalse(first.contains("You can craft"));
        var stack = ItemReader.read(Map.of("id", key), "Fragment", List.of(), 8).orElseThrow();
        game.services().setInventory(match -> match.test(stack));
        String ready = show(blade);
        assertTrue(ready.contains("Carried 8") && ready.contains("You can craft") && ready.contains("8/8"), ready);
    }

    @Test void missingPartFromAShopNamesItsCurrency(@TempDir Path dir) {
        start(dir);
        CraftChoices.SESSION.of(game.session().values())
                .select(game.services().recipes().producing("HYPER_CATALYST").getFirst(), now);
        assertTrue(show().contains("300 Bits"), show());
        var part = ItemReader.read(Map.of("id", "HYPER_CATALYST_UPGRADE"), "Upgrade", List.of(), 1).orElseThrow();
        game.services().setInventory(match -> match.test(part));
        assertFalse(show().contains("300 Bits"), "carried already");
    }

    @Test void mirrorverseInfersFromGridAlone(@TempDir Path dir) {
        start(dir);
        game.warp("mini2A", "rift", "Apple", PROFILE);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("\u23e3 Mirrorverse"))));
        var fragment = new SlotItem(11, "minecraft:diamond", "GIANT_FRAGMENT_LASER", 1,
                GameText.of("Fragment"), List.of());
        var blade = new SlotItem(21, "minecraft:iron_sword", "NECRON_BLADE", 1, GameText.of("Blade"), List.of());
        assertFalse(show(fragment).contains("Keep guide"));
        String panel = show(fragment, blade);
        assertTrue(panel.contains("Keep guide") && panel.contains("Hyperion"), panel);
        assertTrue(mark(10).isEmpty());
        assertEquals("GIANT_FRAGMENT_LASER", mark(31).orElseThrow().picture());
        assertTrue(mark(24).isEmpty());
    }

    @Test void savedSources(@TempDir Path dir) {
        start(dir);
        var settings = game.kernel().settings();
        settings.set(ShoppingList.ITEMS, "HYPERION");
        var choices = CraftChoices.SESSION.of(game.session().values());
        var recipes = game.services().recipes();
        var recipe = recipes.producing("HYPERION").getFirst();
        var details = new RecipeBookDetails(recipes, game.prices(), null, settings, game.session().values(), i -> false);
        assertEquals("Shopping list", choices.saved(details).get(recipe));
        settings.set(ShoppingList.ITEMS, "");
        pick();
        assertEquals("Recent", choices.saved(details).get(recipe));
        choices.toggle(recipe);
        assertEquals("Pinned", choices.saved(details).get(recipe));
        choices.toggle(recipe);
        assertFalse(choices.pinned(recipe));
    }
}
