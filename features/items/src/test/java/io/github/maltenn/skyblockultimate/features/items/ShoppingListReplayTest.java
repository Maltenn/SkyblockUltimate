package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import java.time.Instant;
import java.util.*;

import static io.github.maltenn.skyblockultimate.features.items.ShoppingList.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import io.github.maltenn.skyblockultimate.core.ui.*;
import java.nio.file.Path;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class ShoppingListReplayTest {
    private ReplayHarness game;
    private final List<Map<String, Object>> events = new ArrayList<>();
    private final List<String> lines = new ArrayList<>();

    @BeforeEach void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().iterator().next();
        var selected = module.features().stream().filter(f -> Set.of(Id.of("items.shopping_list"),
                Id.of("items.bazaar_quantity")).contains(f.id())).toList();
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new ModuleDescriptor(module.id(), module.dependsOn(), selected)).showNotices();
        game.prices().name("WHEAT", "Wheat").bazaar("WHEAT", 2, 1);
        location("dynamic");
        game.services().triggers().listen(READY.id(), events::add);
        game.session().values().observe(ValueKey.of("sbu.alert.line", String.class), s -> s.ifPresent(lines::add));
    }

    private void location(String mode) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, mode, null));
    }

    private void profile(int n) {
        for (String line : List.of("You are playing on profile: " + (n == 1 ? "Apple" : "Pear"),
                "Profile ID: 00000000-0000-0000-0000-00000000000" + n))
            game.accept(new Facts.Chat(GameText.of(line), false));
        game.ticks(21);
    }

    private void held(int amount) {
        var wheat = ItemReader.read(Map.of("id", "WHEAT"), "Wheat", List.of(), amount).orElseThrow();
        game.kernel().events().post(new InventorySnapshot(Map.of(0, wheat)));
        game.ticks(21);
    }

    private void set(String text) {
        game.kernel().settings().set(ITEMS, text);
        game.ticks(21);
    }

    @AfterEach void healthy() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    private void key(String id, String name) {
        game.kernel().events().post(new io.github.maltenn.skyblockultimate.api.item.ItemKeyPressed("buy_list",
                id.isEmpty() ? java.util.Optional.empty() : ItemReader.read(Map.of("id", id), name, List.of(), 1),
                name, List.of(), java.util.Optional.of("Forge")));
        game.ticks(21);
    }

    @Test void aKeyPutsAnItemOnTheListAndTakesItOff() {
        profile(1);
        var settings = game.kernel().settings();
        key("WHEAT", "Wheat");
        assertEquals("WHEAT", settings.get(ITEMS));
        assertEquals(1, game.session().values().get(UNITS).orElseThrow());
        assertEquals("Wheat is on the shopping list", lines.getLast());
        key("WHEAT", "Wheat");
        assertEquals("", settings.get(ITEMS));
        set("Wheat:64");
        key("", "Wheat");
        assertEquals("", settings.get(ITEMS), "also by the name it was typed with");
        key("", "Close");
        assertEquals("", settings.get(ITEMS));
        assertEquals("Close can't go on the shopping list", lines.getLast());
    }

    @Test void theCommandTakesAnAmount() {
        profile(1);
        var settings = game.kernel().settings();
        var commands = game.services().modCommands();
        assertEquals("Wheat is on the shopping list", commands.run("buy wheat 1.5k").text());
        assertEquals("WHEAT:1500", settings.get(ITEMS));
        assertEquals("Shopping list: 1,500× Wheat", commands.run("buy").text());
        assertEquals("Unknown item: nothing", commands.run("buy nothing 3").text());
        game.ticks(21);
        assertTrue(List.of("Shopping list copied", "Clipboard unavailable").contains(commands.run("buy copy").text()));
        assertEquals("Wheat is off the shopping list", commands.run("buy Wheat").text());
        settings.set(ITEMS, "Wheat");
        assertEquals("Shopping list cleared", commands.run("buy clear").text());
        assertEquals("", settings.get(ITEMS));
    }

    @Test void aClickInTheRecipeAddsItAndTheProfileKeepsIt() {
        profile(1);
        game.accept(new Facts.MenuOpened(1, GameText.of("Wheat Recipe"), 54));
        game.accept(new Facts.MenuContents(1, List.of(slot(23, "Crafting Table", null), slot(25, "Wheat", "WHEAT"),
                slot(32, "Supercraft", null))));
        var menu = game.kernel().services().get(io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState.class).menu();
        var size = game.services().menuPanels().update(new io.github.maltenn.skyblockultimate.api.item.MenuContents(menu, List.of()),
                io.github.maltenn.skyblockultimate.core.ui.Themes.MODERN, new io.github.maltenn.skyblockultimate.core.ui.ElementLayout(
                        new io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer()));
        assertTrue(size.height() <= 12, "a button and no card while the list is empty: " + size);
        click("Add to shopping list");
        assertEquals("WHEAT", game.kernel().settings().get(ITEMS));
        game.ticks(21);
        game.accept(new Facts.MenuClosed(1));
        profile(2);
        assertEquals("", game.kernel().settings().get(ITEMS));
        profile(1);
        assertEquals("WHEAT:1", game.kernel().settings().get(ITEMS));
        game.accept(new Facts.MenuOpened(2, GameText.of("Wheat Recipe"), 54));
        game.accept(new Facts.MenuContents(2, List.of(slot(23, "Crafting Table", null), slot(25, "Wheat", "WHEAT"),
                slot(32, "Supercraft", null))));
        game.ticks(21);
        click("Take off shopping list");
        assertEquals("", game.kernel().settings().get(ITEMS));
    }

    private static io.github.maltenn.skyblockultimate.domain.fact.SlotItem slot(int slot, String name, String id) {
        return new io.github.maltenn.skyblockultimate.domain.fact.SlotItem(slot, "minecraft:paper", id, 1, GameText.of(name), List.of());
    }

    private void click(String row) {
        var panels = game.services().menuPanels();
        for (int i = 0; i < 20; i++) panels.tick();
        var layout = new io.github.maltenn.skyblockultimate.core.ui.ElementLayout(new io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer());
        var menu = game.kernel().services().get(io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState.class).menu();
        var size = panels.update(new io.github.maltenn.skyblockultimate.api.item.MenuContents(menu, List.of()),
                io.github.maltenn.skyblockultimate.core.ui.Themes.MODERN, layout);
        var canvas = new io.github.maltenn.skyblockultimate.core.ui.TextCanvas(200, 100);
        panels.drawList().replay(canvas);
        assertTrue(canvas.toString().contains(row), canvas.toString());
        for (float y = 0; y < size.height(); y++) {
            var part = panels.partAt(size.width() / 2, y);
            // Rows above it open the Bazaar.
            if (part.flatMap(p -> p.local()).isPresent()) {
                part.get().local().orElseThrow().run();
                return;
            }
        }
        throw new AssertionError("Nothing to click");
    }

    @Test void profileIsolationAndQuiet() {
        profile(1);
        var values = game.session().values();
        assertTrue(values.get(CARD).isEmpty());
        assertTrue(values.get(TARGETS).isEmpty());
        set("Wheat:10");
        assertEquals(10, values.get(UNITS).orElseThrow());
        profile(2);
        assertTrue(values.get(CARD).isEmpty());
        assertTrue(values.get(UNITS).isEmpty());
        profile(1);
        assertEquals(10, values.get(UNITS).orElseThrow());
    }

    private void wheatTier(String tier) {
        var icon = new MenuItem(11, "minecraft:wheat", Optional.of("WHEAT"), 1, "Wheat " + tier, List.of(), false);
        var category = new Menu("collection_category", "Farming Collections", Optional.of("Farming"), 54, List.of(icon));
        game.kernel().events().post(new MenuChanged(Optional.of(category), Optional.empty()));
        game.ticks(21);
    }

    @Test void shoppingReadsProgressAloneAndUnlockingIsQuiet() {
        profile(1);
        var values = game.session().values();
        set("Enchanted Wheat");
        held(1);
        wheatTier("III");
        held(160);
        assertEquals(0, values.get(READY).orElseThrow());
        assertTrue(values.get(CARD).orElseThrow().normal().toString().contains("Locked · Wheat IV"));
        wheatTier("IV");
        assertEquals(1, values.get(READY).orElseThrow());
        assertTrue(lines.isEmpty(), lines.toString());
        assertTrue(events.isEmpty());
        held(159);
        held(160);
        assertEquals(1, events.size());
    }

    @Test void progressRepricesAcrossWarpsAndProfiles() {
        profile(1);
        game.prices().bazaar("ENCHANTED_WHEAT", 500, 490);
        set("Enchanted Wheat");
        var values = game.session().values();
        assertEquals(160, values.get(UNITS).orElseThrow());
        wheatTier("III");
        assertEquals(1, values.get(UNITS).orElseThrow());
        assertEquals(500, values.get(TOTAL).orElseThrow());
        assertEquals("Enchanted Wheat", values.get(NEXT).orElseThrow());
        location("hub");
        game.ticks(21);
        assertEquals(1, values.get(UNITS).orElseThrow());
        profile(2);
        set("Enchanted Wheat");
        assertEquals(160, values.get(UNITS).orElseThrow());
        profile(1);
        assertEquals(1, values.get(UNITS).orElseThrow());
        game.prices().valuation(Valuation.NPC);
        game.ticks(21);
        assertEquals(160, values.get(UNITS).orElseThrow());
        assertTrue(values.get(TOTAL).isEmpty());
        assertTrue(events.isEmpty());
    }

    @Test void collectionReadingUpdatesTheOpenRecipeAndAnObservedPageWins() {
        profile(1);
        game.prices().bazaar("ENCHANTED_WHEAT", 500, 490);
        set("Enchanted Wheat");
        game.accept(new Facts.MenuOpened(1, GameText.of("Bundle Recipe"), 54));
        game.accept(new Facts.MenuContents(1, List.of(slot(10, "Enchanted Wheat", "ENCHANTED_WHEAT"),
                slot(23, "Crafting Table", null), slot(25, "Bundle", "BUNDLE"), slot(32, "Supercraft", null))));
        game.ticks(21);
        assertTrue(panelText().contains("160"), panelText());
        wheatTier("III");
        assertTrue(panelText().contains("Enchanted Wheat"), panelText());
        assertFalse(panelText().contains("160"), panelText());
        game.accept(new Facts.MenuOpened(2, GameText.of("Enchanted Wheat Recipe"), 54));
        game.accept(new Facts.MenuContents(2, List.of(slot(10, "Wheat", "WHEAT"),
                slot(23, "Crafting Table", null), slot(25, "Enchanted Wheat", "ENCHANTED_WHEAT"),
                slot(32, "Supercraft", null))));
        game.ticks(21);
        assertEquals(160, game.session().values().get(UNITS).orElseThrow());
        assertTrue(events.isEmpty());
    }

    private String panelText() {
        var panels = game.services().menuPanels();
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        panels.update(new MenuContents(menu, List.of()), Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(200, 100);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    @Test void stockAndIslandBaseline() {
        profile(1);
        var done = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("items.shopping_list_done"), done::add);
        var values = game.session().values();
        var sacks = values.publish(SackStock.STOCK);
        sacks.set(new SackStock(List.of()));
        set("Enchanted Wheat");
        held(10);
        assertEquals(150, values.get(UNITS).orElseThrow());
        sacks.set(new SackStock(List.of(new SackStock.Entry("Wheat", Optional.of("WHEAT"), 140, true, 0))));
        game.ticks(21);
        assertEquals(10, values.get(UNITS).orElseThrow());
        held(20);
        assertEquals(1, events.size());
        assertEquals(List.of("Enchanted Wheat ready to craft"), lines);
        assertTrue(values.get(CARD).orElseThrow().normal().toString().contains("Ready ×1"), "only crafting is left");
        location("hub");
        game.ticks(21);
        held(20);
        location("dynamic");
        game.ticks(21);
        held(20);
        assertEquals(1, events.size());
        assertEquals(1, lines.size());
        assertEquals(List.of(Map.of("item", "Enchanted Wheat")), done);
    }

    @Test void initialStockAndSettingsAreQuietButNewReadinessCanRepeat() {
        set("Wheat:10");
        held(10);
        assertTrue(events.isEmpty());
        held(5);
        held(11);
        held(12);
        assertEquals(1, events.size());
        held(4);
        held(10);
        assertEquals(2, events.size());
        set("");
        assertTrue(game.session().values().get(TARGETS).isEmpty());
    }

    @Test void npcCountsOnly() {
        game.prices().valuation(Valuation.NPC);
        set("Wheat:10");
        var values = game.session().values();
        assertTrue(values.get(TOTAL).isEmpty());
        String text = values.get(CARD).orElseThrow().normal().toString();
        // The bundled catalogue unpacks a Hay Bale into nine Wheat, but without prices nothing says to get bales.
        assertEquals(10, values.get(UNITS).orElseThrow());
        assertTrue(text.contains("Wheat") && text.contains("×10") && !text.contains("Hay"), text);
        assertFalse(text.contains("Total"));
        assertFalse(values.get(CARD).orElseThrow().details().toString().contains("Instant"));
    }

    @Test void afterQuantityPresets() {
        set("Wheat:10");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Purse: 500,000"))));
        for (var menu : List.of(ShoppingListPanelTest.product("Wheat"),
                ShoppingListPanelTest.other("How many do you want?"))) {
            game.kernel().events().post(new MenuChanged(Optional.of(menu), Optional.empty()));
            var panels = game.services().menuPanels();
            for (int i = 0; i < 20; i++) panels.tick();
            panels.update(new MenuContents(Optional.of(menu), List.of()), Themes.MODERN,
                    new ElementLayout(new FixedWidthMeasurer()));
        }
        var choices = game.services().signSuggestions().suggestAll(List.of());
        assertTrue(choices.size() > 1, choices.toString());
        assertEquals("List", choices.getLast().label());
    }
}
