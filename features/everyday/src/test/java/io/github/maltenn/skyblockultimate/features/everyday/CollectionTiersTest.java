package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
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

    private String panel() {
        var panels = game.services().menuPanels();
        var menu = game.kernel().services().get(SkyblockState.class).menu();
        panels.update(new MenuContents(menu, List.of()), io.github.maltenn.skyblockultimate.core.ui.Themes.MODERN,
                new io.github.maltenn.skyblockultimate.core.ui.ElementLayout(
                        new io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer()));
        var canvas = new io.github.maltenn.skyblockultimate.core.ui.TextCanvas(300, 200);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    @Test void emptyCard() {
        assertEquals(Element.EMPTY, game.hud().widget(Id.of("everyday.collections")).content().apply(values));
    }
}
