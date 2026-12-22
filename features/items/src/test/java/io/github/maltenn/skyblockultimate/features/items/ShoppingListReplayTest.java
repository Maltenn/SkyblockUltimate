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
                new ModuleDescriptor(module.id(), module.dependsOn(), selected));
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
        assertTrue(values.get(CARD).isEmpty());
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
        assertTrue(values.get(COST).isEmpty());
        String text = values.get(CARD).orElseThrow().normal().toString();
        // The bundled catalogue unpacks each hay block into nine wheat. NPC has no direct buy route.
        assertEquals(2, values.get(UNITS).orElseThrow());
        assertTrue(text.contains("Hay Block") && text.contains("×2"), text);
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
