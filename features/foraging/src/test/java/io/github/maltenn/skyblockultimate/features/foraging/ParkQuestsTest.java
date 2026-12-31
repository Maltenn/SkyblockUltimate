package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.ParkQuests.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PathHit;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlocks;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class ParkQuestsTest {
    private static final String BIRCH = "You must complete the Into the Woods Quest to use this!";
    private static final String APPLE = "Profile ID: 11111111-1111-1111-1111-111111111111";
    private static final String PEAR = "Profile ID: 22222222-2222-2222-2222-222222222222";
    private static final Id LINE = Id.of("sbu.alert.line");
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private long now;
    private int server;
    /** Nothing in the way, or a wall. */
    private boolean wall;
    private final VisibleBlocks world = new VisibleBlocks() {
        @Override public boolean available() { return true; }
        @Override public Optional<PathHit> pathHit(List<Vec3> points) {
            return wall ? Optional.of(new PathHit(0, points.getFirst(), points.getFirst())) : Optional.empty();
        }
    };

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("foraging.quests"))).toList());
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), only).showNotices();
        game.services().setVisibleBlocks(world);
        values = game.session().values();
        settings = game.kernel().services().get(Settings.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("foraging_1");
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
        assertTrue(game.alerts().isEmpty());
    }

    private void location(String mode) {
        game.accept(new Facts.Location("mini" + ++server, "SKYBLOCK", null, mode, null));
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void inventory(int count) {
        game.kernel().events().post(new InventorySnapshot(Map.of(
                0, stack("LOG:2", count), 1, stack("ENCHANTED_BIRCH_LOG", 64), 2, stack("LOG", 20))));
    }

    private SkyblockItem stack(String id, int count) {
        return new SkyblockItem(id, Optional.empty(), "", List.of(), count, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    private SackStock sack(int amount, boolean exact) {
        return new SackStock(List.of(new SackStock.Entry("Birch Log", Optional.of("LOG:2"), amount, exact, now)));
    }

    private void menu(String title, String item, String... lines) {
        var menu = new Menu("unknown", title, Optional.empty(), 54,
                List.of(BeaconBoardTest.item(1, "paper", item, false, lines)));
        game.kernel().events().post(new MenuChanged(Optional.of(menu), Optional.empty()));
    }

    private void tag(String name, double x) {
        game.accept(new Facts.Entities("Self", 0, 70, 0,
                List.of(new Facts.SeenEntity(1, "name_tag", name, x, 70, 0, 0, 0))));
    }

    private List<Map<String, Object>> listen(String key) {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("foraging.quest_" + key), events::add);
        return events;
    }

    private void enabled(boolean on) {
        settings.set(Setting.toggle("foraging.quests.enabled", true), on);
        game.kernel().features().refresh();
    }

    private String card() {
        return values.get(CARD).orElseThrow().render(true).toString();
    }

    private void quiet() {
        for (var key : List.of(CARD, NAME, NPC, INDEX, AREA, ITEM, HAVE, NEED, READY, OBJECTIVE, DONE_COUNT)) {
            assertTrue(values.get(key).isEmpty(), key.toString());
        }
        assertTrue(game.services().worldShapes().shapes().isEmpty());
    }

    @Test
    void scopeAndProfileBeforeAndAfterTheIdArrives() {
        quiet();
        chat("You are playing on profile: Apple");
        chat(BIRCH);
        chat(APPLE);
        assertEquals(2L, values.get(INDEX).orElseThrow());
        for (String mode : List.of("dynamic", "foraging_2")) {
            location(mode);
            chat(BIRCH);
            quiet();
        }
        location("hub");
        assertEquals("Charlie", values.get(NPC).orElseThrow());
        chat("You are playing on profile: Pear");
        chat(PEAR);
        quiet();
        chat("You must complete the Foraging Tutorial Quest to use this!");
        assertEquals("Lumber Jack", values.get(NPC).orElseThrow());
        assertTrue(values.get(DONE_COUNT).isEmpty());
        chat("You are playing on profile: Apple");
        chat(APPLE);
        assertEquals("Charlie", values.get(NPC).orElseThrow());
        assertEquals(1L, values.get(DONE_COUNT).orElseThrow());
    }

    @Test
    void waitingForIdAcrossIslandsKeepsSightingsOnTheRightIsland() {
        chat(BIRCH);
        tag("Charlie", 12);
        location("hub");
        chat(APPLE);
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        location("foraging_1");
        assertTrue(game.services().worldShapes().shapes().toString().contains("Charlie (seen here)"));
        assertFalse(values.get(CARD).orElseThrow().render(false).toString().contains("Unlocks"));
        assertTrue(card().contains("Unlocks"));
        var gates = listen("gate");
        var done = listen("done");
        tag("Requires A Helping Hand Quest", 1);
        assertEquals("Kelly", values.get(NPC).orElseThrow());
        assertEquals(1, done.size());
        chat(BIRCH);
        assertEquals(1, gates.size());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
    }

    @Test
    void hubGateAndGiverVariants() {
        location("hub");
        tag(" Requires Foraging Tutorial Quest ", 2);
        tag("Lumber Jack", 9);
        assertTrue(game.services().worldShapes().shapes().toString().contains("Lumber Jack · Foraging Tutorial"));
        location("foraging_1");
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        chat("You must complete the Trial of Fire Quest to use this!");
        assertTrue(card().contains("Trial of Fire I"));
        chat("You must complete the The Rebuild Quest to use this!");
        for (String giver : List.of("Worker Xavier", "Xavier", "Melody")) {
            tag(giver, 10);
            assertTrue(game.services().worldShapes().shapes().toString().contains(giver + " · The Rebuild"));
        }
        menu("Quest Log", "The Park", "✔ The Rebuild");
        quiet();
    }

    @Test
    void countsAndSettings() {
        var gates = listen("gate");
        var ready = listen("ready");
        chat(BIRCH);
        assertEquals(Map.of("quest", "Into the Woods", "index", 2L, "source", "chat"), gates.getFirst());
        assertTrue(card().contains("Charlie · Birch Park"));
        assertTrue(card().contains("64 needed"));
        assertTrue(card().contains("Foraging Tutorial"));
        assertTrue(values.get(HAVE).isEmpty());
        inventory(41);
        assertTrue(card().contains("41/64"));
        var stock = values.publish(SackStock.STOCK);
        stock.set(sack(20, false));
        assertTrue(card().contains("about 61/64"));
        settings.set(COUNT_SACKS, false);
        assertEquals(41L, values.get(HAVE).orElseThrow());
        settings.set(COUNT_SACKS, true);
        stock.set(sack(23, true));
        assertTrue(card().contains("64/64 · ready"));
        assertEquals(1, ready.size());
        assertEquals(64L, ready.getFirst().get("have"));
        settings.set(HUD, false);
        assertTrue(values.get(CARD).isEmpty());
        assertTrue(values.get(READY).orElseThrow());
        settings.set(HUD, true);
        assertTrue(card().contains("64/64"));
    }

    @Test
    void theCardStaysOnTheIslandOfItsQuest() {
        chat(BIRCH);
        assertTrue(values.get(CARD).isPresent());
        location("hub");
        assertTrue(values.get(CARD).isEmpty(), "Charlie is in The Park");
        assertEquals("Charlie", values.get(NPC).orElseThrow());
        location("foraging_1");
        assertTrue(values.get(CARD).isPresent());
    }

    @Test
    void baselineAndCrossings() {
        var ready = listen("ready");
        chat(APPLE);
        inventory(64);
        chat(BIRCH);
        enabled(false);
        enabled(true);
        inventory(64);
        location("hub");
        inventory(64);
        location("foraging_1");
        inventory(64);
        assertTrue(ready.isEmpty());
        assertTrue(values.get(LINE).isEmpty());
        inventory(63);
        inventory(64);
        assertEquals("64 Birch Logs ready · back to Charlie", values.get(LINE).orElseThrow());
        inventory(63);
        inventory(64);
        assertEquals(1, ready.size());
        now += 60_000;
        game.ticks(100);
        settings.set(READY_LINE, false);
        inventory(63);
        inventory(64);
        assertEquals(2, ready.size());
        assertTrue(values.get(LINE).isEmpty());
    }

    @Test
    void firstSackReadIsSilentAndTaskLoreIsScoped() {
        var ready = listen("ready");
        var done = listen("done");
        chat(APPLE);
        chat(BIRCH);
        inventory(10);
        values.publish(SackStock.STOCK).set(sack(54, true));
        assertTrue(ready.isEmpty());
        menu("Other", "Other", " ✔ Into the Woods");
        menu("Quest Log", "Other", "✔ Complete Campfire Trials. (14/5)");
        assertTrue(values.get(CARD).isPresent());
        menu("SkyBlock", "Complete Objectives", " ✔ Into the Woods");
        quiet();
        menu("Quest Log", "Other", " ✔ Into the Woods");
        enabled(false);
        enabled(true);
        chat(BIRCH);
        quiet();
        assertEquals(List.of(Map.of("quest", "Into the Woods", "index", 2L)), done);
        menu("Quest Log", "Other", " ✖ Into the Woods");
        quiet();
        chat(BIRCH);
        assertTrue(values.get(CARD).isPresent());
    }

    @Test
    void aGiverBehindAWallIsNotRemembered() {
        chat(APPLE);
        chat(BIRCH);
        wall = true;
        tag("Charlie", 12);
        game.accept(new Facts.Entities("Self", 0, 70, 0, List.of()));
        assertFalse(game.services().worldShapes().shapes().toString().contains("seen here"));
        wall = false;
        tag("Charlie", 12);
        game.accept(new Facts.Entities("Self", 0, 70, 0, List.of()));
        assertTrue(game.services().worldShapes().shapes().toString().contains("Charlie (seen here)"));
    }

    @Test
    void tagGateDistanceAndRememberedSpot() {
        chat(APPLE);
        var gates = listen("gate");
        tag("Requires Shen's Regalia", 1);
        tag("Requires Into the Woods Quest", 17);
        quiet();
        tag("Requires Into the Woods Quest", 16);
        tag("Requires Into the Woods Quest", 16);
        assertEquals(1, gates.size());
        assertEquals("tag", gates.getFirst().get("source"));
        tag("[Lv5] Charlie", 12);
        tag("Charlie 50/50❤", 12);
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        tag(" Charlie ", 12);
        var label = assertInstanceOf(Shape.Label.class, game.services().worldShapes().shapes().getFirst());
        assertEquals("Charlie · Into the Woods", label.text());
        assertEquals(new Vec3(12, 70.6, 0), label.position());
        assertTrue(label.throughWalls() && label.showDistance());
        settings.set(MARKER, false);
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        settings.set(MARKER, true);
        assertEquals(1, game.services().worldShapes().shapes().size());
        enabled(false);
        quiet();
        assertFalse(game.session().mobs().wanted());
        enabled(true);
        assertInstanceOf(Shape.Beam.class, game.services().worldShapes().shapes().getFirst());
        assertTrue(game.services().worldShapes().shapes().toString().contains("Charlie (seen here)"));
        chat(PEAR);
        chat(BIRCH);
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        tag("Charlie", 6);
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        location("hub");
        assertTrue(game.services().worldShapes().shapes().isEmpty());
    }

    @Test
    void liveObjectiveWinsOnCardOnly() {
        chat(BIRCH);
        inventory(11);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("Objective ⬊"), GameText.of("Collect Birch Logs"), GameText.of("(9/32)"))));
        assertEquals("Collect Birch Logs", values.get(OBJECTIVE).orElseThrow());
        assertTrue(card().contains("9/32"));
        assertFalse(card().contains("11/64"));
        assertEquals(64L, values.get(NEED).orElseThrow());
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("Other"), GameText.of("Collect Birch Logs"), GameText.of("(2/3)"))));
        assertTrue(values.get(OBJECTIVE).isEmpty());
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("Slayer Quest"), GameText.of("Revenant Horror V"))));
        assertTrue(values.get(OBJECTIVE).isEmpty());
        assertTrue(card().contains("11/64"));
        chat("You must complete the Mole Problems Quest to use this!");
        assertTrue(card().contains("Molbert"));
        assertTrue(card().contains("Jungle Logs"));
        assertEquals(512L, values.get(NEED).orElseThrow());
        assertEquals(0L, values.get(HAVE).orElseThrow());
    }
}
