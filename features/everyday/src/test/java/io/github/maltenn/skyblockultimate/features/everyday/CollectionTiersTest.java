package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.*;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class CollectionTiersTest {
    private static Recording menus =
            Recording.read(Path.of("../../testkit/src/test/resources/recordings/live/2026-12-14-menus.jsonl.gz"));
    private static final String APPLE = "00000000-0000-0000-0000-000000000001";
    private Instant now = Instant.EPOCH.plusSeconds(1_000_000);
    private ReplayHarness game;
    private Values values;
    private final List<Map<String, Object>> goals = new ArrayList<>();

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini1", "mining_3", "Apple", APPLE);
        game.prices().name("SAND", "Sand").name("ENCHANTED_SAND", "Enchanted Sand");
        assertFalse(game.services().recipes().producing("ENCHANTED_SAND").isEmpty());
        game.services().triggers().listen(Id.of("collecting.goal_reached"), goals::add);
        values = game.session().values();
        pass(4);
    }

    /** The largest recording: do not hold it for the tests that follow. */
    @AfterAll static void release() { menus = null; }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void pass(int seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    /** The recorded menus of one title, as Hypixel sent them. */
    private void open(String title) {
        boolean copying = false;
        for (var timed : menus.facts()) {
            if (timed.fact() instanceof Facts.MenuOpened opened) {
                if (copying) break;
                copying = opened.title().plain().equals(title);
            }
            if (copying && (timed.fact() instanceof Facts.MenuOpened || timed.fact() instanceof Facts.MenuContents)) {
                game.accept(timed.fact());
            }
        }
        assertTrue(copying, title);
    }

    private void close() { game.accept(new Facts.MenuClosed(0)); }

    private void look(String title) {
        open(title);
        close();
    }

    private void gain(String id, int count) {
        game.kernel().events().post(count > 0 ? new ItemGained(id, id, id, count) : new ItemLost(id, id, id, -count));
    }

    private void sack(int seconds, String... rows) {
        game.kernel().events().post(new ChatReceived("[Sacks] +1 item. (Last " + seconds + "s.)", List.of(rows)));
    }

    private Object value(String key) { return values.get(Id.of("collecting." + key)).orElse(null); }
    private String run(String input) { return game.services().modCommands().run("collection " + input).text(); }
    private String card() {
        return game.hud().widget(Id.of("everyday.collections")).content().apply(values).toString();
    }

    @Test void recordedPagesAreRead() {
        look("Mining Collections");
        assertTrue(run("").contains("Sulphur VIII 9.2k left"), run(""));
        assertTrue(run("sand").contains("10.6k left to Sand VIII"), run("sand"));
        look("Boss Collections");
        assertTrue(run("off").startsWith("No collection"));
        assertTrue(run("").contains("Scarf I 1 left"), run(""));
        assertFalse(game.services().modCommands().run("collection scarf").done());
        assertTrue(game.services().modCommands().run("collection coal").text().contains("no next tier"));
    }

    @Test void categorySurvivesAnIndividualReadingAndWarp() {
        look("Mining Collections");
        look("Sand Collection");
        game.warp("mini2", "hub", "Apple", APPLE);
        var tracker = game.kernel().services().get(io.github.maltenn.skyblockultimate.api.track.Trackers.class)
                .tracker(Id.of("everyday.collections"));
        String text = tracker.label("tiers").orElseThrow();
        var book = TierBook.decode(text);
        assertEquals("Mining", book.category("SAND"));
        assertEquals(14_375, book.get("SAND").have());
        var old = TierBook.decode(text.lines().filter(line -> !line.startsWith("category\t"))
                .collect(java.util.stream.Collectors.joining("\n")));
        assertEquals("", old.category("SAND"));
        assertEquals(book.get("SAND"), old.get("SAND"));
    }

    @Test void viewerRanksRecordedCategoriesAndMarksGains() {
        var screens = new ArrayList<ClientMenus.Model>();
        game.kernel().services().register(ClientMenus.class, (owner, opened) -> {
            screens.add(opened);
            return Optional.of(opened::closed);
        });
        look("Mining Collections");
        var tracker = game.kernel().services().get(io.github.maltenn.skyblockultimate.api.track.Trackers.class)
                .tracker(Id.of("everyday.collections"));
        var book = TierBook.decode(tracker.label("tiers").orElseThrow());
        assertFalse(book.get("COAL").exact());
        assertFalse(book.get("COAL").unfinished());
        assertTrue(book.named("Copper Ingot").isEmpty(), "undiscovered, no amount or goal");
        game.services().triggers().fire(Id.of("everyday.profile_open"), Map.of());
        var menu = screens.getLast();
        menu.click(53, 0);
        var items = menu.items();
        assertEquals("Maxed " + (book.all().size() - book.closest().size()) + "/" + book.all().size()
                + " · " + book.closest().size() + " open", at(items, 9).name());
        assertTrue(at(items, 9).lore().contains("On the pages you opened"));
        assertTrue(at(items, 10).name().startsWith("Mining · "));
        assertTrue(at(items, 10).lore().getFirst().startsWith("Sulphur VIII"));
        assertTrue(at(items, 11).name().startsWith("Sulphur"));
        assertTrue(items.stream().noneMatch(i -> i.name().startsWith("Coal") || i.name().startsWith("Copper Ingot")));
        menu.click(49, 0);
        look("Boss Collections");
        gain("SAND", 10);
        pass(1);
        game.warp("mini2", "hub", "Apple", APPLE);
        game.services().triggers().fire(Id.of("everyday.profile_open"), Map.of());
        menu = screens.getLast();
        menu.click(53, 0);
        items = menu.items();
        assertTrue(at(items, 10).name().startsWith("Boss · "));
        assertTrue(at(items, 11).lore().contains("Sand VIII · ~10,615 left"));
        assertEquals("Scarf · Tier 0", at(items, 12).name());
        var sand = items.stream().filter(i -> i.name().equals("Sand · Tier 7")).findFirst().orElseThrow();
        assertEquals(Optional.of("SAND"), sand.skyblockId());
        assertTrue(sand.lore().containsAll(List.of("~10,615 left to tier 8", "~14,385/25,000",
                "+25,000 Mining Experience")), sand.toString());
        assertTrue(sand.lore().getLast().startsWith("Seen "));
        menu.click(49, 0);
    }

    private static MenuItem at(List<MenuItem> items, int slot) {
        return items.stream().filter(item -> item.slot() == slot).findFirst().orElseThrow();
    }

    @Test void silentUntilAPageWasOpened() {
        look("Mining Collections");
        gain("SAND", 64);
        pass(1);
        assertNull(value("name"));
        look("Sand Collection");
        assertEquals("Sand", value("name")); // gathered a moment ago
        assertEquals(14_375L, value("have")); // the menu's number wins
        gain("SAND", 10);
        pass(1);
        assertEquals("Sand", value("name"));
        assertEquals(14_385L, value("have"));
        assertEquals(10_615L, value("left"));
        assertTrue(card().contains("Sand VIII") && card().contains("~10.6k") && card().contains("57.5%"), card());
        pass(200);
        assertNull(value("name"));
    }

    @Test void anyUnfinishedOneWhenAsked() {
        look("Mining Collections");
        game.kernel().settings().set(CollectionTiers.WHICH, "unfinished");
        gain("SAND", 5);
        gain("COAL", 50);
        pass(1);
        assertEquals("Sand", value("name"));
    }

    @Test void compactorsCountOnceAndEnchantedDropsNot() {
        look("Sand Collection");
        gain("SAND", 170);
        pass(1);
        gain("SAND", -160);
        gain("ENCHANTED_SAND", 1);
        pass(1);
        assertEquals(14_375L + 170, value("have"));
        gain("ENCHANTED_SAND", 5);
        pass(1);
        assertEquals(14_375L + 170, value("have"));
        // The product arrives one step later.
        gain("SAND", 160);
        pass(1);
        gain("SAND", -160);
        pass(1);
        gain("ENCHANTED_SAND", 1);
        pass(1);
        assertEquals(14_375L + 330, value("have"));
        sack(5, " +320 Sand (Mining Sack)", " -320 Sand (Mining Sack)", " +2 Enchanted Sand (Mining Sack)");
        pass(1);
        assertEquals(14_375L + 650, value("have"));
    }

    @Test void inventoryIntoSackIsNoSecondGain() {
        look("Sand Collection");
        gain("SAND", 64);
        pass(1);
        gain("SAND", -64);
        pass(20);
        sack(30, " +64 Sand (Mining Sack)");
        pass(1);
        assertEquals(14_375L + 64, value("have"));
    }

    @Test void insertingIntoSacksInAMenuIsNoSecondGain() {
        look("Sand Collection");
        gain("SAND", 64);
        pass(1);
        game.kernel().events().post(new InventoryShifted(Map.of("SAND", -64)));
        pass(5);
        sack(5, " +64 Sand (Mining Sack)");
        pass(1);
        assertEquals(14_375L + 64, value("have"));
        // Crafted by hand, or put away in another form: later sand is new.
        game.kernel().events().post(new InventoryShifted(Map.of("SAND", -160, "ENCHANTED_SAND", 1)));
        game.kernel().events().post(new InventoryShifted(Map.of("ENCHANTED_SAND", -64)));
        pass(1);
        sack(5, " +100 Sand (Mining Sack)");
        pass(1);
        assertEquals(14_375L + 164, value("have"));
    }

    @Test void theRateIsOfThisCollectionAlone() {
        look("Mining Collections");
        for (int i = 0; i < 60; i++) {
            gain("COAL", 10);
            pass(20);
        }
        look("Sand Collection");
        for (int i = 0; i < 4; i++) {
            gain("SAND", 10);
            pass(20);
        }
        long rate = (Long) value("per_hour");
        assertTrue(rate >= 1_500, "10 every 20 seconds, whatever was mined before: " + rate);
    }

    @Test void aFinishedCoopCollectionIsNoLongerOpen() {
        var book = new TierBook();
        book.put(new CollectionProgress("SAND", "Sand", 8, 49_950, 0, List.of(50_000L), "", 5, true));
        book.put(new CollectionProgress("SAND", "Sand", 9, 50_000, 200, List.of(), "", 9, false));
        assertEquals(List.of(), book.closest());
    }

    @Test void sackMessageOverlappingTheMenuCountsItsRest() {
        pass(20);
        look("Sand Collection");
        pass(10);
        sack(30, " +300 Sand (Mining Sack)");
        pass(1);
        assertEquals(14_375L + 100, value("have"));
    }

    @Test void countedGainsReachTheNextTier() {
        look("Sand Collection");
        gain("SAND", 10_625);
        pass(1);
        assertTrue(card().contains("Sand IX"), card());
        look("Sand Collection");
        assertEquals(14_375L, value("have"));
    }

    @Test void aPauseOfTheTrackersKeepsTheCollectionRight() {
        look("Sand Collection");
        run("sand 14.4k");
        game.services().trackers().setPaused(true);
        gain("SAND", 40);
        pass(1);
        assertEquals(14_415L, value("have"));
        assertEquals(1, goals.size());
    }

    @Test void goalTellsOnceAndSurvivesAWarp() {
        look("Sand Collection");
        assertTrue(run("sand 14.4k").contains("25 left to 14.4k"), run("sand 14.4k"));
        gain("SAND", 10);
        pass(1);
        assertTrue(card().contains("Sand 14.4k"), card());
        game.warp("mini2", "hub", "Apple", APPLE);
        pass(4);
        assertEquals(14_385L, value("have"));
        gain("SAND", 40);
        pass(2);
        assertEquals(List.of(Map.of("collection", "Sand", "amount", 14_400L)), goals);
        assertEquals(1, game.said().stream().filter(line -> line.contains("goal reached")).count());
        assertTrue(run("").contains("to Sand VIII"), run(""));
    }

    @Test void otherProfileStartsEmpty() {
        look("Sand Collection");
        game.warp("mini2", "hub", "Pear", "00000000-0000-0000-0000-000000000002");
        pass(4);
        assertFalse(game.services().modCommands().run("collection").done());
        game.warp("mini3", "hub", "Apple", APPLE);
        pass(4);
        assertTrue(run("sand").contains("10.6k"), run("sand"));
    }

    @Test void savedBookSurvivesDamage() {
        var book = new TierBook();
        book.put(new CollectionProgress("SAND", "Sand", 7, 14_375, 0, List.of(25_000L, 50_000L), "+25,000 Mining Experience", 5, false));
        String saved = book.encode();
        var again = TierBook.decode(saved + "x\ty\nSAND\t\t-1\tNaN\t\t\t\t\t\n");
        assertEquals(book.get("SAND"), again.get("SAND"));
        assertEquals(1, again.all().size());
        // A category page names one tier: the later ones stay known.
        again.put(new CollectionProgress("SAND", "Sand", 7, 15_000, 0, List.of(25_000L), "", 9, false));
        assertEquals(List.of(25_000L, 50_000L), again.get("SAND").goals());
        // A rounded co-op sum does not replace a number that fits it.
        again.put(new CollectionProgress("SAND", "Sand", 7, 15_100, 200, List.of(), "", 9, false));
        assertEquals(15_000, again.get("SAND").have());
    }

    @Test void taskListAddsUpTheRecordedMenu() {
        MenuItem[] none = {};
        assertEquals(0, LevelTasksRead.read(new Menu("unknown", "Ways to Level Up", Optional.empty(), 54, List.of(none))).need());
        open("Ways to Level Up");
        var read = LevelTasksRead.read(game.kernel().services().get(SkyblockState.class).menu().orElseThrow());
        assertEquals("Bestiary Progress", read.tasks().getFirst().name());
        assertEquals(2_438, read.tasks().getFirst().left());
        assertEquals(20_214 + 1_439 + 2_760 + 2_140 + 12_400 + 11_560 + 6_316 + 1_232 + 327, read.need());
        assertEquals(15_495 + 456 + 986 + 1_355 + 6_326 + 7_879 + 4_135 + 649 + 135, read.have());
        assertTrue(read.tasks().stream().noneMatch(task -> task.name().equals("Mining Fiesta")));
        close();
    }

    @Test void panelsBesideTheRecordedMenus() {
        open("Mining Collections");
        assertTrue(panel().contains("Sulphur VIII"), panel());
        close();
        open("Ways to Level Up");
        assertTrue(panel().contains("Bestiary Progress") && panel().contains("+2,438"), panel());
        close();
    }

    private static final String FOODS = "Tasks ➜ Consumables";

    @Test void recordedFoodIconsRankByRemainingCostPerXp() {
        game.kernel().settings().set(LevelTasks.ROWS, 20L);
        game.prices().bazaar("VERY_MOLDY_BREAD", 100, 1).bazaar("REAPER_PEPPER", 5_000, 1)
                .bazaar("METAPHYSICAL_SERUM", 1, 1).bazaar("BRAIN_FOOD", 1, 1)
                .lowestBin("MOBY_DUCK_COLLECTOR_EDITION", 50_000_000)
                .averageBin("MOBY_DUCK_COLLECTOR_EDITION", 400, 450)
                .bazaarBook("VERY_MOLDY_BREAD", new BazaarBook(List.of(), List.of(
                        new BazaarBook.Level(100, 2, 1), new BazaarBook.Level(200, 3, 1)), 0, 0, now));
        open(FOODS);
        var icons = LevelTasksRead.foods(game.kernel().services().get(SkyblockState.class).menu().orElseThrow());
        assertEquals(21, icons.size());
        String wide = panel();
        assertTrue(wide.contains("192") && wide.contains("Next page not read"), wide);
        assertFalse(wide.contains("Serum") || wide.contains("Brain Food"), wide);
        assertTrue(wide.contains("800") && wide.contains("80") && wide.contains("450") && wide.contains("90"), wide);
        int bread = wide.indexOf("Very Moldy Bread");
        int duck = wide.indexOf("Moby-Duck");
        int pepper = wide.indexOf("Reaper Peppers");
        assertTrue(bread >= 0 && bread < duck && duck < pepper && pepper < wide.indexOf("No price"), wide);
        String narrow = panel(120);
        assertTrue(narrow.contains("Very Moldy Bread") && narrow.contains("×5") && narrow.contains("800")
                && narrow.contains("Coins/XP") && narrow.contains("No price"), narrow);
        game.prices().bazaar("REAPER_PEPPER", 10, 1);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        String changed = panel();
        assertTrue(changed.indexOf("Reaper Peppers") < changed.indexOf("Very Moldy Bread"), changed);
    }

    @Test void noMarketKeepsTheRecordedXpList() {
        open(FOODS);
        String original = panel();
        assertTrue(original.contains("+50") && !original.contains("Coins/XP"), original);
        game.prices().bazaar("REAPER_PEPPER", 100, 1).valuation(Valuation.NPC);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.VALUATION));
        assertEquals(original, panel());
        game.prices().valuation(Valuation.MARKET).bazaarUpdated(Instant.EPOCH).binUpdated(Instant.EPOCH);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertEquals(original, panel());
    }

    @Test void cheaperRecipeUsesTheIconIdAndAnotherCategoryKeepsXp() {
        game.prices().bazaar("ENCHANTED_SAND", 900, 1).bazaar("SAND", 1, 1);
        game.accept(new Facts.MenuOpened(87, GameText.of(FOODS), 45));
        // A synthetic future food with a real recipe and no matching name in the item catalogue.
        game.accept(new Facts.MenuContents(87, List.of(new SlotItem(10, "minecraft:player_head", "ENCHANTED_SAND", 1,
                GameText.of("Sandwich"), List.of(GameText.of("Gain +2 XP for consuming the Very"),
                GameText.of("     6/10 XP"))))));
        String recipe = panel(120);
        assertTrue(recipe.contains("Craft") && recipe.contains("×2") && recipe.contains("320"), recipe);
        open("Tasks ➜ Core");
        assertTrue(panel().contains("XP left") && !panel().contains("Sandwich"), panel());
    }

    private void secondPage() {
        game.accept(new Facts.MenuOpened(88, GameText.of("Another title"), 45));
        game.accept(new Facts.MenuContents(88, List.of(new SlotItem(10, "minecraft:player_head", "NEW_FOOD", 1,
                GameText.of("New food"), List.of(GameText.of("Gain +5 XP per Brain Food consumed."),
                GameText.of("     11/25 XP"), GameText.of("This task can be completed 5 times!"))))));
    }

    @Test void partialFoodAndUnknownPageTitleOnlyWithinOneVisit() {
        game.prices().bazaar("NEW_FOOD", 14, 1).bazaar("REAPER_PEPPER", 1000, 1);
        open(FOODS);
        secondPage();
        String both = panel();
        assertTrue(both.contains("New food") && both.contains("×3") && both.contains("42")
                && both.contains("Reaper Peppers") && !both.contains("Next page not read"), both);
        open(FOODS);
        assertEquals(both, panel());
        open("Ways to Level Up");
        assertTrue(panel().contains("Bestiary Progress") && !panel().contains("Coins/XP"), panel());
        open(FOODS);
        assertFalse(panel().contains("New food"));
        secondPage();
        game.accept(new Facts.MenuClosed(88));
        open(FOODS);
        assertFalse(panel().contains("New food"));
        secondPage();
        game.warp("mini2", "hub", "Apple", APPLE);
        open(FOODS);
        assertTrue(panel().contains("Next page not read") && !panel().contains("New food"), panel());
    }

    private String panel() { return panel(Float.POSITIVE_INFINITY); }

    private String panel(float width) {
        var panels = game.services().menuPanels();
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        var size = panels.update(new MenuContents(menu, List.of()), io.github.maltenn.skyblockultimate.core.ui.Themes.MODERN,
                new io.github.maltenn.skyblockultimate.core.ui.ElementLayout(
                        new io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer()), width);
        assertTrue(size.width() <= width, size.toString());
        var canvas = new io.github.maltenn.skyblockultimate.core.ui.TextCanvas(300, 200);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    @Test void emptyCard() {
        assertEquals(Element.EMPTY, game.hud().widget(Id.of("everyday.collections")).content().apply(values));
    }
}
