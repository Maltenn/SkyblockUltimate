package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.items.CraftSteps.*;
import static io.github.maltenn.skyblockultimate.features.items.ShoppingList.AMOUNTS;
import static io.github.maltenn.skyblockultimate.features.items.ShoppingList.CARD;
import static io.github.maltenn.skyblockultimate.features.items.ShoppingList.COST;
import static io.github.maltenn.skyblockultimate.features.items.ShoppingList.DEPTH;
import static io.github.maltenn.skyblockultimate.features.items.ShoppingList.ITEMS;
import static io.github.maltenn.skyblockultimate.features.items.ShoppingList.LORE_MINUTES;
import static io.github.maltenn.skyblockultimate.features.items.ShoppingList.PLANS;
import static io.github.maltenn.skyblockultimate.features.items.ShoppingList.REMEMBER;
import static io.github.maltenn.skyblockultimate.features.items.ShoppingList.TOOLTIP;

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

class CraftStepsTest {
    private static final ValueKey<String> SAID = ValueKey.of("sbu.alert.line", String.class);
    private static final String SCYTHE = "Frozen Scythe";
    private static final String HAVE = "✔ 12/4 Ice";
    private static final List<String> TIER = List.of("Progress: 70.8%", " 176,942/250k", "", "Rewards:", "  Frozen Scythe Recipe");
    private ReplayHarness game;
    private Values values;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(100000),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        values = game.session().values();
        settings = game.kernel().settings();
        game.prices().name("SCYTHE", SCYTHE).name("ICE", "Ice").name("WATER", "Water");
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
        open(SCYTHE + " Recipe", slot(10, "Ice", "ICE", 4, List.of()), slot(23, "Crafting Table", null, 1, List.of()),
                slot(25, SCYTHE, "SCYTHE", 1, List.of()),
                slot(32, "Supercraft", null, 1, List.of(lines)));
    }

    private String panel() {
        var panels = game.services().menuPanels();
        for (int i = 0; i < 20; i++) panels.tick();
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        panels.update(new MenuContents(menu, List.of()), Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(180, 260);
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
        settings.set(ITEMS, "SCYTHE:5; Unknown");
        settings.set(ShoppingList.MULTIPLIER, 5L);
        game.ticks(21);
        var text = panel();
        assertTrue(text.contains("Max 3") && text.contains("Next craft"), text);
        assertTrue(text.contains("To buy ×5") && text.contains("Ice") && text.contains("×8"), text);
        assertTrue(text.contains("On your list: 5 left") && text.contains("Take off shopping list"), text);
        assertTrue(text.contains("Ready") && text.contains("Short 244 Ice"), text);
        settings.set(SupercraftMax.PANEL, false);
        text = panel();
        assertTrue(text.contains("To buy") && !text.contains("Max") && !text.contains("Runs out") && !text.contains("Next craft"), text);
        assertEquals(1, values.get(COUNT).orElseThrow());
        assertEquals(8, values.get(MISSING_ITEMS).orElseThrow());
        assertEquals(SCYTHE, values.get(NEXT_TARGET).orElseThrow());
        var ice = ItemReader.read(Map.of("id", "ICE"), "Ice", List.of(), 1).orElseThrow();
        var tip = new TooltipLine("Shopping list: 8 more · Frozen Scythe", TooltipLine.YELLOW);
        assertTrue(game.services().tooltips().lines(ice).contains(tip));
        settings.set(TOOLTIP, false);
        game.ticks(21);
        assertFalse(game.services().tooltips().lines(ice).contains(tip));
        settings.set(ShoppingList.MENU, false);
        assertFalse(panel().contains("To buy"));
        game.prices().bazaar("ICE", 5, 4);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertEquals(40, values.get(MISSING_COST).orElseThrow());
        settings.set(ShoppingList.MENU, true);
        game.ticks(21);
        assertEquals(java.util.Set.of("bz Ice"), commands());
        settings.set(ShoppingList.CLICK, false);
        assertTrue(commands().isEmpty());
        settings.set(COST, false);
        assertTrue(values.get(MISSING_COST).isEmpty());
        game.ticks(21);
        assertFalse(card().contains("Total"), card());
        settings.set(Setting.toggle("items.shopping_list.enabled", true), false);
        game.kernel().features().refresh();
        for (var key : List.of(COUNT, TARGETS_READY, TARGETS_DONE, NEXT_TARGET, MISSING_ITEMS, MISSING_COST,
                LOCKED_TARGETS, SAVED_RECIPES, CRAFTED_SESSION, CARD)) assertTrue(values.get(key).isEmpty(), key.toString());
    }

    private String card() {
        return values.get(CARD).map(c -> c.normal().toString()).orElse("");
    }

    @Test
    void anUnopenedRecipeComesFromTheCatalogueAndTheForgeCounts() {
        profile(1);
        game.prices().name("ENCHANTED_DIAMOND_BLOCK", "Enchanted Diamond Block").name("REFINED_DIAMOND", "Refined Diamond");
        settings.set(ITEMS, "Refined Diamond:2");
        assertEquals(1, values.get(COUNT).orElseThrow());
        assertEquals(102400, values.get(MISSING_ITEMS).orElseThrow());
        game.kernel().events().post(new InventorySnapshot(Map.of(0, ItemReader.read(
                Map.of("id", "ENCHANTED_DIAMOND_BLOCK"), "Enchanted Diamond Block", List.of(), 4).orElseThrow())));
        assertEquals(0, values.get(MISSING_ITEMS).orElseThrow());
        game.ticks(21);
        assertTrue(card().contains("Ready to forge ×2"), card());
    }

    @Test
    void blocksAreNotUnpackedToMakeWhatTheyAreMadeOf() {
        profile(1);
        game.prices().name("ENCHANTED_DIAMOND", "Enchanted Diamond").name("DIAMOND", "Diamond")
                .name("DIAMOND_BLOCK", "Block of Diamond");
        settings.set(ITEMS, "Enchanted Diamond");
        assertEquals(160, values.get(MISSING_ITEMS).orElseThrow());
        game.ticks(21);
        var rows = card();
        assertTrue(rows.contains("×160"), rows);
        assertFalse(rows.contains("Block of Diamond"), rows);
    }

    @Test
    void aCatalogueRecipeIsLockedWhileItsCollectionSaysSo() {
        profile(1);
        game.prices().name("ENCHANTED_DIAMOND", "Enchanted Diamond").name("DIAMOND", "Diamond");
        open("Diamond Collection", slot(11, "Diamond IV", null, 1,
                List.of("Progress: 70.8%", " 708/1k", "", "Rewards:", "  Enchanted Diamond Recipe")));
        settings.set(ITEMS, "Enchanted Diamond");
        assertEquals(1, values.get(LOCKED_TARGETS).orElseThrow());
        open("Diamond Collection", slot(11, "Diamond IV", null, 1,
                List.of("Progress: 100%", " 1k/1k", "", "Rewards:", "  Enchanted Diamond Recipe")));
        settings.set(ITEMS, "Enchanted Diamond:2");
        assertEquals(0, values.get(LOCKED_TARGETS).orElseThrow());
    }

    @Test
    void aClickPutsTheOpenRecipeOnTheListAndTakesItOff() {
        profile(1);
        settings.set(AMOUNTS, "2");
        recipe(HAVE);
        assertTrue(panel().contains("Add to shopping list"), panel());
        clickLast();
        assertEquals("SCYTHE", settings.get(ITEMS));
        assertTrue(panel().contains("Take off shopping list"), panel());
        clickLast();
        assertEquals("", settings.get(ITEMS));
    }

    private void clickLast() {
        var panels = game.services().menuPanels();
        for (int i = 0; i < 20; i++) panels.tick();
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        var size = panels.update(new MenuContents(menu, List.of()), Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var found = new java.util.LinkedHashSet<Runnable>();
        for (int y = 0; y < size.height(); y++) panels.partAt(size.width() / 2f, y).flatMap(p -> p.local()).ifPresent(found::add);
        found.iterator().next().run();
    }

    @Test
    void collectionAndLockedRecipe() {
        profile(1);
        settings.set(ITEMS, SCYTHE);
        recipe(HAVE, "Recipe not unlocked!");
        open("Ice Collection", slot(11, "Ice X", null, 1, TIER));
        assertTrue(game.services().tooltips().iconLines(TIER, false).contains(
                new TooltipLine("Unlocks Frozen Scythe on your shopping list", TooltipLine.AQUA)));
        open("Ice Collection", slot(8, "Go Back", null, 1, List.of()));
        recipe(HAVE, "Recipe not unlocked!");
        assertTrue(panel().contains("Ice X · 70.8%"), panel());
        assertEquals(1, values.get(LOCKED_TARGETS).orElseThrow());
        assertEquals(0, values.get(TARGETS_READY).orElseThrow());
        game.ticks(21);
        assertTrue(card().contains("Locked · Ice X · 70.8%"), card());
        settings.set(AMOUNTS, "1");
        assertFalse(panel().contains("Ready"), panel());
        settings.set(ITEMS, "");
        assertTrue(panel().contains("Locked · Ice X · 70.8%"), panel());
    }

    private CraftAccess access() {
        return CraftAccess.Inputs.read(values).build(game.kernel().services().get(
                io.github.maltenn.skyblockultimate.api.track.Trackers.class));
    }

    /** The page was read before the level: until now only opening it again brought the recipe back. */
    @Test
    void aLevelReachedLaterOpensALockedPage() {
        String id = "RED_CLAW_ARTIFACT";
        profile(1);
        game.prices().name(id, "Red Claw Artifact");
        Runnable locked = () -> open("Red Claw Artifact Recipe", slot(10, "Ice", "ICE", 4, List.of()),
                slot(23, "Crafting Table", null, 1, List.of()), slot(25, "Red Claw Artifact", id, 1, List.of()),
                slot(32, "Supercraft", null, 1, List.of(HAVE, "Recipe not unlocked!")));
        chat("Wolf Slayer LVL 1 - Next LVL in 123,456 XP!");
        locked.run();
        game.accept(new Facts.MenuClosed(1));
        assertTrue(access().locked(id));
        chat("Wolf Slayer LVL 9 - Next LVL in 123,456 XP!");
        assertFalse(access().locked(id));
        // Locked although the level is there: the page knows better than our table.
        locked.run();
        assertTrue(access().locked(id));
        chat("Zombie Slayer LVL 2 - Next LVL in 123,456 XP!");
        assertTrue(access().locked(id));
    }

    @Test
    void aTierOnTheCategoryPageEndsAnOlderPercentage() {
        var book = new CraftPlanBook();
        book.replace("Ice", List.of(new CraftPlanUnlocks.Unlock(SCYTHE, "Ice", "X", java.util.OptionalDouble.of(70.8), false, "", false)));
        for (int tier : List.of(9, 10)) {
            var now = new io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress(Map.of("Ice",
                    new io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress.Collection(tier, 0)), java.util.Set.of(), Map.of());
            assertEquals(tier == 10, book.reached(now));
            assertEquals(tier == 9, book.lock(SCYTHE).isPresent());
        }
    }

    /** Reached while the list was off: the saved page still says what it waited for. */
    @Test
    void aSavedLockRemembersThatItWaits() {
        var item = new CraftPlanBook.Item("Red Claw Artifact", java.util.Optional.of("RED_CLAW_ARTIFACT"));
        var page = new CraftPlanBook.Saved(new CraftPlanBook.Recipe(item, 1,
                List.of(new CraftPlanBook.Material(item, 1, false)), true), 1, Map.of());
        for (boolean early : List.of(true, false)) {
            var book = new CraftPlanBook();
            book.save(page);
            assertTrue(book.reached(wolf(early ? 1 : 9)) == early);
            var saved = book.encode();
            var later = CraftPlanBook.decode(key -> java.util.Optional.ofNullable(saved.get(key)));
            assertTrue(later.lockedId("RED_CLAW_ARTIFACT"));
            assertSame(later, later.after(wolf(early ? 1 : 9)));
            assertEquals(!early, later.after(wolf(9)).lockedId("RED_CLAW_ARTIFACT"));
            assertTrue(later.lockedId("RED_CLAW_ARTIFACT"), "a copy changed, not the shared book");
        }
    }

    private static io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress wolf(int level) {
        return new io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress(Map.of(), java.util.Set.of(), Map.of("Wolf", level));
    }

    /** "COLLECTION LEVEL UP" opens the recipe, not the next look at the menu. */
    @Test
    void aCollectionThatLevelsUpCountsAtOnce() {
        var progress = io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress.VALUE;
        profile(1);
        chat("  COLLECTION LEVEL UP Ice IX➜X");
        assertEquals(10, values.get(progress).orElseThrow().collections().get("Ice").tier());
        chat("  COLLECTION LEVEL UP Ice III➜IV");
        assertEquals(10, values.get(progress).orElseThrow().collections().get("Ice").tier(), "a tier never falls");
        profile(2);
        assertFalse(values.get(progress).orElseThrow().collections().containsKey("Ice"));
        profile(1);
        assertEquals(10, values.get(progress).orElseThrow().collections().get("Ice").tier());
    }

    @Test
    void chatWaitsForStockAndOnlyAlertsOnce() {
        profile(1);
        settings.set(ITEMS, SCYTHE + ":3");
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
        assertEquals("Frozen Scythe done", values.get(SAID).orElseThrow());
        var lines = new ArrayList<String>();
        game.services().alerts().log().listen(entry -> {
            if (entry.kind().equals("line")) lines.add(entry.text());
        });
        game.ticks(40);
        assertTrue(lines.stream().noneMatch(line -> line.endsWith(" done")), "said once: " + lines);
    }

    @Test
    void sackAndInventoryUpdatesWithoutAlert() {
        profile(1);
        // The test supplies the sacks.
        for (String feature : List.of("sack_contents", "sack_pins", "sack_watch", "kits", "clean_out")) {
            settings.set(Setting.toggle("items." + feature + ".enabled", true), false);
        }
        game.kernel().features().refresh();
        var sacks = values.publish(SackStock.STOCK);
        settings.set(ITEMS, SCYTHE + ":2");
        settings.set(ShoppingList.LINE, false);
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
        assertTrue(values.get(SAID).isEmpty());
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
        settings.set(ITEMS, "Frozen Scythe:2; Other:2");
        recipe(HAVE);
        recipe("✖ 0/4 Ice");
        assertEquals(1, saves.size());
        recipe("✖ 0/4 Ice", "Recipe not unlocked!");
        assertEquals(2, saves.size());
        open("Other Recipe", slot(10, "Ice", "ICE", 3, List.of()),
                slot(23, "Crafting Table", null, 1, List.of()), slot(25, "Other", "OTHER", 1, List.of()),
                slot(32, "Supercraft", null, 1, List.of("✖ 0/3 Ice")));
        var ice = ItemReader.read(Map.of("id", "ICE"), "Ice", List.of(), 1).orElseThrow();
        game.ticks(21);
        assertTrue(game.services().tooltips().lines(ice).contains(
                new TooltipLine("Shopping list: 14 more · Frozen Scythe · +1", TooltipLine.YELLOW)));
        settings.set(AMOUNTS, "1k, nope");
        assertTrue(panel().contains("1 amount not read"), panel());
    }

    @Test
    void changingDepthReplansImmediately() {
        profile(1);
        settings.set(ITEMS, SCYTHE);
        open("Ice Recipe", slot(10, "Water", "WATER", 5, List.of()), slot(25, "Ice", "ICE", 1, List.of()),
                slot(32, "Supercraft", null, 1, List.of("✖ 0/5 Water")));
        recipe("✖ 0/4 Ice");
        assertEquals(20, values.get(MISSING_ITEMS).orElseThrow());
        settings.set(DEPTH, 1L);
        assertEquals(4, values.get(MISSING_ITEMS).orElseThrow());
    }

    @Test
    void aTargetReachedBeforeAnIslandChangeIsNotAnnouncedAgain() {
        profile(1);
        recipe(HAVE);
        game.accept(new Facts.MenuClosed(1));
        settings.set(ITEMS, "SCYTHE:5");
        var done = listen("target_done");
        held(1);
        held(5);
        assertEquals(1, done.size());
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "mining_1", null));
        profile(1);
        held(5);
        assertEquals(1, done.size(), "the first reading is what you already had");
    }

    @Test
    void aPartToCraftFirstStandsAboveWhatIsMissing() {
        profile(1);
        settings.set(ITEMS, SCYTHE);
        open("Ice Recipe", slot(10, "Water", "WATER", 5, List.of()), slot(25, "Ice", "ICE", 1, List.of()),
                slot(32, "Supercraft", null, 1, List.of("✔ 20/5 Water")));
        recipe("✖ 0/4 Ice");
        game.ticks(21);
        assertTrue(card().contains("Craft first") && card().contains("Ice ×4"), card());
        assertFalse(card().contains("Ready"), card());
    }

    @Test
    void theOldPlanJoinsEveryProfileOnce() {
        profile(1);
        settings.set(ITEMS, "SCYTHE:2; WATER:3");
        // What the settings file brings from the craft plan.
        settings.set(PLANS, "SCYTHE:5; Ice");
        profile(2);
        assertEquals("SCYTHE:5; Ice:1", settings.get(ITEMS));
        profile(1);
        assertEquals("SCYTHE:7; WATER:3; Ice:1", settings.get(ITEMS));
        settings.set(ITEMS, "WATER:3");
        profile(2);
        profile(1);
        assertEquals("WATER:3", settings.get(ITEMS), "taken off stays off");
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "mining_1", null));
        profile(1);
        assertEquals("WATER:3", settings.get(ITEMS), "and after a warp");
        // A damaged note about the join must neither lose the plan nor count it twice.
        game.services().trackers().tracker(Id.of("shopping_list")).setLabel("plans", "broken");
        settings.set(ITEMS, "SCYTHE:2");
        profile(2);
        profile(1);
        assertEquals("SCYTHE:2; Ice:1", settings.get(ITEMS));
    }
}
