package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.core.item.RecipeRegistry;
import io.github.maltenn.skyblockultimate.core.price.CraftGraph;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class RecipeBookModelTest {
    private final RecipeRegistry recipes = new RecipeRegistry(Runnable::run);
    private final List<Map<String, Object>> viewed = new ArrayList<>();
    private ReplayHarness game;
    private Settings settings;
    private RecipeBookDetails details;
    private ClientMenus.Model menu;

    private static Recipe row(String key, RecipeKind kind, long coins, RecipeStack... inputs) {
        return new Recipe(key + kind, kind, List.of(inputs), List.of(new RecipeStack(key, 1, 0)), coins,
                kind == RecipeKind.FORGE || kind == RecipeKind.KAT_UPGRADE
                        ? Optional.of(Duration.ofHours(6)) : Optional.empty(),
                kind == RecipeKind.NPC_SHOP ? Optional.of("Albert (NPC)") : Optional.empty(), Optional.empty());
    }

    @BeforeEach void setup(@TempDir Path dir) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(RecipeBook.ID)).toList());
        game = ReplayHarness.withServices(dir, () -> Instant.EPOCH, only);
        settings = game.kernel().settings();
        game.kernel().services().register(ClientMenus.class, (owner, opened) -> {
            assertNull(menu);
            menu = opened;
            return Optional.of(() -> {
                menu.closed();
                menu = null;
            });
        });
        game.services().triggers().listen(RecipeBook.VIEWED, viewed::add);
        var rows = new ArrayList<Recipe>();
        rows.add(row("BLADE", RecipeKind.CRAFTING, 0, new RecipeStack("GEM", 2, 0), new RecipeStack("GEM", 1, 8)));
        rows.add(row("BLADE", RecipeKind.FORGE, 0, new RecipeStack("ORE", 3, 1)));
        rows.add(row("GEM", RecipeKind.NPC_SHOP, 200));
        rows.add(row("SAND:1", RecipeKind.NPC_SHOP, 10));
        rows.add(row("FROG;1", RecipeKind.KAT_UPGRADE, 500, new RecipeStack("FROG;0", 1, 0)));
        for (int i = 0; i < 46; i++) rows.add(row("TEST_" + i, RecipeKind.CRAFTING, 0));
        recipes.load(() -> rows);
        var prices = game.prices().bazaar("GEM", 100, 90).bazaar("BLADE", 500, 400);
        details = new RecipeBookDetails(recipes, prices, new CraftGraph(recipes, prices), settings,
                game.session().values(), match -> false);
    }

    private void open(String input) {
        var request = RecipeBookCommand.run(input);
        var index = RecipeBookSearch.index(recipes, game.prices());
        var model = new RecipeBookModel(index, request, index.find(request), details, settings,
                viewed::add, () -> {}, () -> {});
        menu = model;
        model.opened();
    }

    private MenuItem slot(int i) {
        return menu.items().stream().filter(s -> s.slot() == i).findFirst().orElseThrow();
    }

    @Test void gridPriceStockAlternativesAndHistory() {
        open("blade");
        assertEquals(2, slot(10).count());
        assertEquals("GEM", slot(30).skyblockId().orElseThrow());
        assertEquals("1/2", slot(49).name());
        assertEquals(List.of("Cost 300", "Sells 400", "Profit 95", "Missing: 3 items"), slot(40).lore());
        assertEquals(95.0, viewed.getFirst().get("profit"));
        assertEquals(0, details.missing(Map.of("GEM", 3L), Map.of("GEM", 3L)));
        game.session().values().publish(SackStock.STOCK).set(new SackStock(List.of(
                new SackStock.Entry("Gem", Optional.of("GEM"), 3, true, 0))));
        menu.click(10, 0);
        assertTrue(slot(40).lore().containsAll(List.of("Albert (NPC)", "200 coins")));
        menu.click(51, 0);
        assertTrue(slot(40).lore().contains("Can make now"));
        menu.click(53, 0);
        assertEquals("2/2", slot(49).name());
        assertTrue(slot(40).lore().containsAll(List.of("6h", "Cost ?")));
        assertFalse(viewed.getLast().containsKey("profit"));
        menu.click(45, 0);
        assertEquals("Craft", slot(40).name());
    }

    @Test void pagingFilterUsesAndZeroRows() {
        open("test");
        assertEquals("1/2", slot(49).name());
        menu.click(53, 0);
        assertEquals("2/2", slot(49).name());
        menu.click(0, 0);
        assertEquals(List.of("Sells ?", "Can make now"), slot(40).lore());
        menu.click(51, 0);
        assertEquals("2/2", slot(49).name());
        menu.click(47, 0);
        assertEquals("Kind: Craft", slot(47).name());
        open("uses:gem");
        assertEquals("Blade", slot(25).name());
        menu.click(25, 0);
        assertEquals("1/2", slot(49).name());
    }

    @Test void variantIdDoesNotBecomeAQuantity() {
        open("SAND:1");
        menu.click(47, 0);
        assertEquals(List.of(new ShoppingListBook.Goal("SAND:1", 1)),
                ShoppingListBook.resolve(settings.get(ShoppingList.ITEMS), "", game.prices(), recipes).goals());
    }

    @Test void katAndListRoundTrip() {
        settings.set(ShoppingList.ITEMS, "GEM:2");
        open("FROG;1");
        assertTrue(slot(40).lore().containsAll(List.of("500 coins", "6h", "Sells ?")));
        menu.click(47, 0);
        assertEquals(List.of(new ShoppingListBook.Goal("GEM", 2), new ShoppingListBook.Goal("FROG;1", 1)),
                ShoppingListBook.resolve(settings.get(ShoppingList.ITEMS), "", game.prices(), recipes).goals());
        settings.set(Setting.toggle("items.shopping_list.enabled", true), false);
        open("gem");
        assertTrue(menu.items().stream().noneMatch(s -> s.slot() == 47));
    }

    @Test void combinesInventoryAndSacks() {
        var held = new SkyblockItem("GEM", Optional.empty(), "Gem", List.of(), 2, Optional.empty(), "",
                false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
        game.session().values().publish(SackStock.STOCK).set(new SackStock(List.of(
                new SackStock.Entry("Gem", Optional.of("GEM"), 1, true, 0))));
        details = new RecipeBookDetails(recipes, game.prices(), details.costs(), settings,
                game.session().values(), match -> match.test(held));
        open("blade");
        assertEquals(true, viewed.getFirst().get("craftable"));
        assertTrue(slot(40).lore().contains("Can make now"));
    }

    @Test void profileAndOrder() {
        settings.set(RecipeBook.PRICE, "order");
        open("blade");
        assertTrue(slot(40).lore().contains("Cost 270.3"));
        game.prices().valuation(Valuation.NPC).npc("GEM", 5).npc("BLADE", 15);
        open("blade");
        assertTrue(slot(40).lore().containsAll(List.of("NPC prices", "Cost 15", "Sells 15")));
        assertFalse(slot(40).lore().contains("Profit 0"));
    }

    @Test void onlyActiveOnSkyblockAndReleasesHandle() {
        var enabled = Setting.toggle("items.recipe_book.enabled", true);
        Runnable fire = () -> game.services().triggers().fire(RecipeBook.OPEN, Map.of("query", "hyperion"));
        fire.run();
        assertNull(menu);
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        settings.set(enabled, false);
        game.kernel().features().refresh();
        fire.run();
        assertNull(menu);
        settings.set(enabled, true);
        game.kernel().features().refresh();
        fire.run();
        fire.run();
        assertEquals("Hyperion", slot(25).name());
        assertEquals(1, viewed.size());
        menu.click(52, 0);
        assertNull(menu);
        fire.run();
        assertNotNull(menu);
        settings.set(enabled, false);
        game.kernel().features().refresh();
        assertNull(menu);
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }
}
