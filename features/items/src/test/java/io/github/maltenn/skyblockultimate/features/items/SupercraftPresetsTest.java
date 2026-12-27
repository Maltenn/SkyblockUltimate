package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.items.SupercraftPresets.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

class SupercraftPresetsTest {
    private static final ValueKey<String> LINE = ValueKey.of("sbu.alert.line", String.class);
    private static final String SCYTHE = "Frozen Scythe";
    private static final String HAVE = "✔ 12/4 Ice";
    private static final List<String> TIER = List.of("Progress: 70.8%", " 176,942/250k", "", "Rewards:", "  Frozen Scythe Recipe");
    private ReplayHarness game;
    private Values values;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(100000),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        settings = game.kernel().settings();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private List<Map<String, Object>> listen(String suffix) {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("items.supercraft_" + suffix), events::add);
        return events;
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void profile(int n) {
        chat("You are playing on profile: " + (n == 1 ? "Apple" : "Pear"));
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + n);
    }

    private SlotItem slot(int slot, String name, String id, int count, List<String> lines) {
        return new SlotItem(slot, "minecraft:ice", id, count, GameText.of(name), lines.stream().map(GameText::of).toList());
    }

    private void open(String title, SlotItem... slots) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(slots)));
    }

    private void recipe(String... lines) {
        open(SCYTHE + " Recipe", slot(10, "Ice", "ICE", 4, List.of()), slot(25, SCYTHE, "SCYTHE", 1, List.of()),
                slot(32, "Supercraft", null, 1, List.of(lines)));
    }

    private String panel() {
        var panels = game.services().menuPanels();
        for (int i = 0; i < 20; i++) panels.tick();
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        panels.update(new MenuContents(menu, List.of()), Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(180, 100);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    /** What clicks on the panel's rows would send. */
    private java.util.Set<String> commands() {
        var panels = game.services().menuPanels();
        for (int i = 0; i < 20; i++) panels.tick();
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        var size = panels.update(new MenuContents(menu, List.of()), Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var found = new java.util.HashSet<String>();
        for (int y = 0; y < size.height(); y++) panels.partAt(size.width() / 2f, y)
                .ifPresent(part -> part.click().ifPresent(b -> found.add(b.command())));
        return found;
    }

    private void held(int n) {
        var stack = ItemReader.read(Map.of("id", "SCYTHE"), SCYTHE, List.of(), n).orElseThrow();
        game.kernel().events().post(new InventorySnapshot(Map.of(0, stack)));
    }

    @Test
    void quietUntilConfiguredAndSeparateFromMaximum() {
        profile(1);
        var saves = listen("recipe_saved");
        recipe(HAVE);
        assertFalse(panel().contains("Craft amounts"));
        game.accept(new Facts.MenuClosed(1));
        recipe(HAVE);
        assertEquals(1, saves.size());
        assertEquals(1, values.get(SAVED_RECIPES).orElseThrow());
        settings.set(AMOUNTS, "2, 64");
        assertTrue(panel().contains("Craft amounts"), panel());
        settings.set(TARGETS, "SCYTHE:5; Unknown");
        var text = panel();
        assertTrue(text.contains("Max 3") && text.contains("Next craft"), text);
        assertTrue(text.contains("Craft plan") && text.contains("5 · 5 crafts") && text.contains("Short 8"), text);
        assertTrue(text.contains("Ready") && text.contains("Short 244 Ice"), text);
        settings.set(SupercraftMax.PANEL, false);
        text = panel();
        assertTrue(text.contains("Craft plan") && !text.contains("Max") && !text.contains("Runs out") && !text.contains("Next craft"), text);
        assertEquals(1, values.get(COUNT).orElseThrow());
        assertEquals(8, values.get(MISSING_ITEMS).orElseThrow());
        assertEquals(SCYTHE, values.get(NEXT_TARGET).orElseThrow());
        var ice = ItemReader.read(Map.of("id", "ICE"), "Ice", List.of(), 1).orElseThrow();
        var tip = new TooltipLine("Craft plan: 8 more · Frozen Scythe", TooltipLine.YELLOW);
        assertTrue(game.services().tooltips().lines(ice).contains(tip));
        settings.set(TOOLTIP, false);
        assertFalse(game.services().tooltips().lines(ice).contains(tip));
        settings.set(PANEL, false);
        assertFalse(panel().contains("Craft plan"));
        settings.set(HUD_ROWS, 1L);
        assertEquals(1, values.get(CARD).orElseThrow().rows().size());
        assertEquals(List.of("Short 2 items", "Ready ×14", "Locked · Ice X 70.8%", "Enchanted Cocoa Beans ×2.1k", "1.4M"),
                CraftPlanCard.preview().rows().stream().map(CraftPlanCard.Row::value).toList());
        game.prices().name("ICE", "Ice").bazaar("ICE", 5, 4);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertEquals(40, values.get(MISSING_COST).orElseThrow());
        settings.set(PANEL, true);
        assertEquals(java.util.Set.of("bz Ice"), commands());
        settings.set(SupercraftPresets.CLICK, false);
        assertTrue(commands().isEmpty());
        settings.set(COST, false);
        assertTrue(values.get(MISSING_COST).isEmpty());
        settings.set(Setting.toggle("items.supercraft_presets.enabled", true), false);
        game.kernel().features().refresh();
        for (var key : List.of(COUNT, TARGETS_READY, TARGETS_DONE, NEXT_TARGET, MISSING_ITEMS, MISSING_COST,
                LOCKED_TARGETS, SAVED_RECIPES, CRAFTED_SESSION, CARD)) assertTrue(values.get(key).isEmpty(), key.toString());
    }

    @Test
    void anUnopenedRecipeComesFromTheCatalogueAndTheForgeCounts() {
        profile(1);
        game.prices().name("ENCHANTED_DIAMOND_BLOCK", "Enchanted Diamond Block").name("REFINED_DIAMOND", "Refined Diamond");
        settings.set(TARGETS, "Refined Diamond:2");
        assertEquals(1, values.get(COUNT).orElseThrow());
        assertEquals(102400, values.get(MISSING_ITEMS).orElseThrow());
        game.kernel().events().post(new InventorySnapshot(Map.of(0, ItemReader.read(
                Map.of("id", "ENCHANTED_DIAMOND_BLOCK"), "Enchanted Diamond Block", List.of(), 4).orElseThrow())));
        assertEquals(0, values.get(MISSING_ITEMS).orElseThrow());
        assertTrue(values.get(CARD).orElseThrow().rows().getFirst().value().contains("Ready to forge ×2")
                || values.get(CARD).orElseThrow().rows().getFirst().value().contains("Open your sacks once"),
                values.get(CARD).orElseThrow().rows().toString());
    }

    @Test
    void blocksAreNotUnpackedToMakeWhatTheyAreMadeOf() {
        profile(1);
        game.prices().name("ENCHANTED_DIAMOND", "Enchanted Diamond").name("DIAMOND", "Diamond")
                .name("DIAMOND_BLOCK", "Block of Diamond");
        settings.set(TARGETS, "Enchanted Diamond");
        assertEquals(160, values.get(MISSING_ITEMS).orElseThrow());
        var rows = values.get(CARD).orElseThrow().rows().toString();
        assertFalse(rows.contains("Block of Diamond"), rows);
    }

    @Test
    void aCatalogueRecipeIsLockedWhileItsCollectionSaysSo() {
        profile(1);
        game.prices().name("ENCHANTED_DIAMOND", "Enchanted Diamond").name("DIAMOND", "Diamond");
        open("Diamond Collection", slot(11, "Diamond IV", null, 1,
                List.of("Progress: 70.8%", " 708/1k", "", "Rewards:", "  Enchanted Diamond Recipe")));
        settings.set(TARGETS, "Enchanted Diamond");
        assertEquals(1, values.get(LOCKED_TARGETS).orElseThrow());
        open("Diamond Collection", slot(11, "Diamond IV", null, 1,
                List.of("Progress: 100%", " 1k/1k", "", "Rewards:", "  Enchanted Diamond Recipe")));
        settings.set(TARGETS, "Enchanted Diamond:2");
        assertEquals(0, values.get(LOCKED_TARGETS).orElseThrow());
    }

    @Test
    void aClickPlansTheOpenRecipeAndStops() {
        profile(1);
        settings.set(AMOUNTS, "2");
        recipe(HAVE);
        assertTrue(panel().contains("Plan this recipe"), panel());
        clickLast();
        assertEquals("SCYTHE", settings.get(TARGETS));
        assertTrue(panel().contains("Stop planning"), panel());
        clickLast();
        assertEquals("", settings.get(TARGETS));
    }

    private void clickLast() {
        var panels = game.services().menuPanels();
        for (int i = 0; i < 20; i++) panels.tick();
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        var size = panels.update(new MenuContents(menu, List.of()), Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var found = new java.util.LinkedHashSet<Runnable>();
        for (int y = 0; y < size.height(); y++) panels.partAt(size.width() / 2f, y).flatMap(p -> p.local()).ifPresent(found::add);
        // The craft plan's own card stands above the buy list's.
        found.iterator().next().run();
    }

    @Test
    void collectionAndLockedRecipe() {
        profile(1);
        settings.set(TARGETS, SCYTHE);
        recipe(HAVE, "Recipe not unlocked!");
        open("Ice Collection", slot(11, "Ice X", null, 1, TIER));
        assertTrue(game.services().tooltips().iconLines(TIER, false).contains(
                new TooltipLine("Unlocks target Frozen Scythe", TooltipLine.AQUA)));
        open("Ice Collection", slot(8, "Go Back", null, 1, List.of()));
        recipe(HAVE, "Recipe not unlocked!");
        assertTrue(panel().contains("Ice X · 70.8%"), panel());
        assertEquals(1, values.get(LOCKED_TARGETS).orElseThrow());
        assertEquals(0, values.get(TARGETS_READY).orElseThrow());
        settings.set(TARGETS, "");
        assertTrue(panel().contains("Unlock"), panel());
    }

    @Test
    void chatWaitsForStockAndOnlyAlertsOnce() {
        profile(1);
        settings.set(TARGETS, SCYTHE + ":3");
        var done = listen("target_done");
        var crafted = listen("crafted");
        var ready = listen("plan_ready");
        recipe(HAVE);
        assertEquals(1, ready.size());
        chat("You Supercrafted Frozen Scythe x3!");
        chat("You Supercrafted Enchanted Ender Pearl!");
        assertEquals(4, values.get(CRAFTED_SESSION).orElseThrow());
        assertEquals(true, crafted.getFirst().get("target"));
        assertEquals(false, crafted.getLast().get("target"));
        assertTrue(done.isEmpty());
        held(3);
        held(1);
        held(3);
        assertEquals(1, done.size());
        assertEquals(1, values.get(TARGETS_DONE).orElseThrow());
        assertEquals("Frozen Scythe target reached", values.get(LINE).orElseThrow());
        var lines = new ArrayList<String>();
        game.services().alerts().log().listen(entry -> {
            if (entry.kind().equals("line")) lines.add(entry.text());
        });
        game.ticks(40);
        assertTrue(lines.stream().noneMatch(line -> line.endsWith(" done")), "the Buy list follows this plan: " + lines);
    }

    @Test
    void sackAndInventoryUpdatesWithoutAlert() {
        profile(1);
        // The test supplies the sacks.
        for (String feature : List.of("sack_contents", "sack_pins", "sack_watch")) {
            settings.set(Setting.toggle("items." + feature + ".enabled", true), false);
        }
        game.kernel().features().refresh();
        var sacks = values.publish(SackStock.STOCK);
        settings.set(TARGETS, SCYTHE + ":2");
        settings.set(DONE_ALERT, false);
        recipe(HAVE);
        game.accept(new Facts.MenuClosed(1));
        settings.set(LORE_MINUTES, 0L);
        assertEquals(8, values.get(MISSING_ITEMS).orElseThrow());
        held(1);
        assertEquals(4, values.get(MISSING_ITEMS).orElseThrow());
        sacks.set(new SackStock(List.of(new SackStock.Entry("Ice", Optional.of("ICE"), 4, true, 0))));
        assertEquals(1, values.get(TARGETS_READY).orElseThrow());
        sacks.set(new SackStock(List.of(new SackStock.Entry(SCYTHE, Optional.of("SCYTHE"), 1, true, 0))));
        assertEquals(1, values.get(TARGETS_DONE).orElseThrow());
        assertTrue(values.get(LINE).isEmpty());
    }

    @Test
    void pendingReadAndProfileIsolation() {
        recipe(HAVE);
        profile(1);
        assertEquals(1, values.get(SAVED_RECIPES).orElseThrow());
        profile(2);
        assertEquals(0, values.get(SAVED_RECIPES).orElseThrow());
        settings.set(REMEMBER, false);
        recipe(HAVE);
        assertEquals(1, values.get(SAVED_RECIPES).orElseThrow());
        profile(1);
        settings.set(REMEMBER, true);
        profile(2);
        assertEquals(0, values.get(SAVED_RECIPES).orElseThrow());
        profile(1);
        assertEquals(1, values.get(SAVED_RECIPES).orElseThrow());
    }

    @Test
    void sharedTooltipAndChangedRecipeOnly() {
        profile(1);
        var saves = listen("recipe_saved");
        settings.set(TARGETS, "Frozen Scythe:2; Other:2");
        recipe(HAVE);
        recipe("✖ 0/4 Ice");
        assertEquals(1, saves.size());
        recipe("✖ 0/4 Ice", "Recipe not unlocked!");
        assertEquals(2, saves.size());
        open("Other Recipe", slot(10, "Ice", "ICE", 3, List.of()),
                slot(32, "Supercraft", null, 1, List.of("✖ 0/3 Ice")));
        var ice = ItemReader.read(Map.of("id", "ICE"), "Ice", List.of(), 1).orElseThrow();
        assertTrue(game.services().tooltips().lines(ice).contains(
                new TooltipLine("Craft plan: 14 more · Frozen Scythe · +1", TooltipLine.YELLOW)));
        settings.set(AMOUNTS, "1k, nope");
        assertTrue(panel().contains("1 entry not read"), panel());
    }

    @Test
    void changingDepthReplansImmediately() {
        profile(1);
        settings.set(TARGETS, SCYTHE);
        open("Ice Recipe", slot(10, "Water", "WATER", 5, List.of()), slot(25, "Ice", "ICE", 1, List.of()),
                slot(32, "Supercraft", null, 1, List.of("✖ 0/5 Water")));
        recipe("✖ 0/4 Ice");
        assertEquals(20, values.get(MISSING_ITEMS).orElseThrow());
        settings.set(DEPTH, 0L);
        assertEquals(4, values.get(MISSING_ITEMS).orElseThrow());
    }

    @Test
    void aTargetReachedBeforeAnIslandChangeIsNotAnnouncedAgain() {
        profile(1);
        recipe(HAVE);
        game.accept(new Facts.MenuClosed(1));
        settings.set(TARGETS, "SCYTHE:5");
        var done = listen("target_done");
        held(1);
        held(5);
        assertEquals(1, done.size());
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "mining_1", null));
        profile(1);
        held(5);
        assertEquals(1, done.size(), "the first reading is what you already had");
    }
}
