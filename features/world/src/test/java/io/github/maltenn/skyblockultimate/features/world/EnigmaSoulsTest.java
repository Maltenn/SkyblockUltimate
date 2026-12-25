package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EnigmaSoulsTest {
    @TempDir Path folder;
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private long now;
    private Vec3 feet = new Vec3(.5, 70.5, .5);
    private final List<Map<String, Object>> finds = new ArrayList<>();
    private final List<Map<String, Object>> complete = new ArrayList<>();

    @BeforeEach
    void start() {
        boot(null);
        settings.set(EnigmaSouls.MAX_MARKERS, 2L);
        settings.set(EnigmaSouls.IMPORT, "Wyld Woods/Tough Bark=1,70,0;B=10,70,0;C=20,70,0");
    }

    private void boot(String json) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        if (json != null) game.kernel().settings().loadJson(json);
        settings = game.kernel().settings();
        values = game.kernel().services().get(Values.class);
        var triggers = game.kernel().services().get(Triggers.class);
        triggers.listen(EnigmaSouls.SOUL_FOUND, finds::add);
        triggers.listen(EnigmaSouls.ALL_FOUND, complete::add);
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.ofNullable(feet); }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("rift");
        profile(1);
    }

    @AfterEach
    void clean() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    private void island(String name) { game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, name, null)); }
    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }
    private void profile(int id) {
        chat("You are playing on profile: " + (id == 1 ? "Apple" : "Banana"));
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + id);
    }
    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }
    /** Without the line along known ground, which CollectorWaysTest covers. */
    private List<Shape> marks() {
        return shapes().stream().filter(s -> !(s instanceof Shape.Line) && !(s instanceof Shape.Guide)).toList();
    }

    @Test
    void importFindAndCount() {
        assertEquals("", settings.get(EnigmaSouls.IMPORT));
        assertEquals(54L, values.get(EnigmaSouls.KNOWN).orElseThrow());
        assertEquals(5, marks().size());
        assertTrue(game.services().worldShapes().tagged().stream().anyMatch(group -> "helpers".equals(group.category())));
        assertInstanceOf(Shape.Outline.class, shapes().getFirst());
        assertInstanceOf(Shape.Beam.class, shapes().get(1));
        assertInstanceOf(Shape.Label.class, shapes().get(2));
        assertEquals("Tough Bark Soul", values.get(EnigmaSouls.NEAREST).orElseThrow());
        assertEquals(1.0, values.get(EnigmaSouls.NEAREST_DISTANCE).orElseThrow());
        var store = game.services().waypoints();
        assertEquals(2, store.on("rift").size());
        assertTrue(store.savedOn("rift").isEmpty());
        chat("SOUL! You unlocked an Enigma Soul!");
        chat("You have found 31/52 Souls in the Rift Dimension!");
        assertEquals(Map.of("name", "Tough Bark", "zone", "Wyld Woods", "x", 1, "y", 70, "z", 0,
                "found", 1L, "total", 52L, "learned", false), finds.getFirst());
        assertEquals(31L, values.get(EnigmaSouls.FOUND).orElseThrow());
        assertEquals(21L, values.get(EnigmaSouls.MISSING).orElseThrow());
        assertFalse(store.on("rift").stream().anyMatch(w -> w.x() == 1));
        settings.set(EnigmaSouls.SHOW_FOUND, true);
        assertEquals(6, marks().size());
        feet = new Vec3(21.5, 70.5, .5);
        now += 1000;
        game.ticks(20);
        assertEquals("C Soul", values.get(EnigmaSouls.NEAREST).orElseThrow());
        chat("You already found this Enigma Soul!");
        assertEquals(1, finds.size());
        assertEquals("B Soul", values.get(EnigmaSouls.NEAREST).orElseThrow());
    }

    @Test
    void globalFindAndProfileRestart() {
        feet = new Vec3(-50.5, 70.5, .5);
        chat("SOUL! You unlocked an Enigma Soul!");
        assertEquals(true, finds.getFirst().get("learned"));
        assertEquals("", finds.getFirst().get("name"));
        game.services().flush();
        clean();
        boot(game.kernel().settings().toJson());
        assertEquals(55L, values.get(EnigmaSouls.KNOWN).orElseThrow());
        assertEquals(1L, values.get(EnigmaSouls.FOUND).orElseThrow());
        profile(2);
        assertEquals(0L, values.get(EnigmaSouls.FOUND).orElseThrow());
        assertEquals("Soul", values.get(EnigmaSouls.NEAREST).orElseThrow());
        profile(1);
        assertEquals(1L, values.get(EnigmaSouls.FOUND).orElseThrow());
    }

    /** The first day with a bundled list, without an import. */
    private void newPlayer() {
        settings.reset(EnigmaSouls.LEARNED);
        settings.reset(EnigmaSouls.MAX_MARKERS);
        boot(game.kernel().settings().toJson());
        feet = new Vec3(-30.5, 71, 90.5);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ Wyld Woods"))));
        game.ticks(40);
    }

    private String card() { return game.hud().widget(Id.of("world.enigma_souls")).content().apply(values).toString(); }

    @Test
    void bundledPlacesStayQuiet() {
        newPlayer();
        assertEquals(52L, values.get(EnigmaSouls.KNOWN).orElseThrow());
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(EnigmaSouls.NEAREST).isEmpty());
        assertEquals(io.github.maltenn.skyblockultimate.api.ui.Element.EMPTY.toString(), card());
        assertTrue(game.said().isEmpty(), game.said().toString());
        // The game counts 31, we saw one: the other places may be found already.
        chat("SOUL! You unlocked an Enigma Soul!");
        chat("You have found 31/52 Souls in the Rift Dimension!");
        assertEquals("Next to Enigma", finds.getLast().get("name"));
        assertTrue(shapes().isEmpty());
        assertTrue(card().contains("Open the Rift Guide to see what you miss"), card());
        game.accept(new Facts.MenuOpened(1, GameText.of("Wyld Woods ➜ Enigma Souls"), 54));
        game.accept(new Facts.MenuContents(1, List.of(slot(1, "✔ Enigma: Next to Enigma", "Completed!"),
                slot(2, "Enigma: Fleespook", "✖ Not completed yet!"))));
        game.accept(new Facts.MenuClosed(1));
        assertEquals("Fleespook Soul", values.get(EnigmaSouls.NEAREST).orElseThrow());
        assertEquals(3, marks().size());
        assertEquals("Fleespook Soul", ((Shape.Label) marks().getLast()).text());
        game.warp("mini2B", "rift", "Apple", "00000000-0000-0000-0000-000000000001");
        assertEquals(3, marks().size());
    }

    private void page() {
        game.accept(new Facts.MenuOpened(1, GameText.of("Wyld Woods ➜ Enigma Souls"), 54));
        game.accept(new Facts.MenuContents(1, List.of(slot(1, "Enigma: Next to Enigma", "✖ Not completed yet!"),
                slot(2, "Enigma: Fleespook", "✖ Not completed yet!"))));
        game.accept(new Facts.MenuClosed(1));
    }

    private void wait(int minutes) {
        now += minutes * 60_000L;
        game.ticks(20);
    }

    @Test
    void restsHalfAnHourAfterTheLastSign() {
        newPlayer();
        feet = new Vec3(200, 71, 200);
        page();
        assertEquals(5, marks().size());
        assertTrue(values.get(EnigmaSouls.GUIDING).orElseThrow());
        assertTrue(card().contains("Enigma Souls"), card());
        wait(20);
        chat("You have already found this Enigma Soul!");
        wait(20);
        assertFalse(marks().isEmpty(), "the last sign counts");
        game.warp("mini2B", "rift", "Apple", "00000000-0000-0000-0000-000000000001");
        assertFalse(marks().isEmpty(), "a warp is no end");
        wait(11);
        assertEquals(List.of(), shapes());
        assertEquals(List.of(), game.services().waypoints().on("rift"));
        assertFalse(values.get(EnigmaSouls.GUIDING).orElseThrow());
        assertEquals(io.github.maltenn.skyblockultimate.api.ui.Element.EMPTY.toString(), card());
        assertTrue(values.get(EnigmaSouls.NEAREST).isPresent(), "widgets of the player go on");
        game.warp("mini3C", "rift", "Apple", "00000000-0000-0000-0000-000000000001");
        assertEquals(List.of(), shapes(), "nor does a warp begin one");

        // Passing by: a plain outline, only in sight.
        feet = new Vec3(-30.5, 71, 90.5);
        game.ticks(20);
        assertFalse(shapes().isEmpty());
        for (Shape shape : shapes()) assertFalse(assertInstanceOf(Shape.Outline.class, shape).throughWalls());

        feet = new Vec3(200, 71, 200);
        page();
        assertEquals(5, marks().size(), "back at once");
        assertTrue(card().contains("Enigma Souls"), card());
    }

    @Test
    void theHuntEndsWithoutMarkersToo() {
        newPlayer();
        settings.set(EnigmaSouls.MARKERS, false);
        page();
        assertTrue(card().contains("Enigma Souls"), card());
        wait(31);
        assertEquals(io.github.maltenn.skyblockultimate.api.ui.Element.EMPTY.toString(), card());
    }

    @Test
    void onEveryVisitForThoseWhoWantIt() {
        newPlayer();
        feet = new Vec3(200, 71, 200);
        settings.set(EnigmaSouls.HUNTING_ONLY, false);
        assertEquals(List.of(), shapes(), "still nothing before the Guide");
        page();
        wait(31);
        assertEquals(5, marks().size());
        assertTrue(card().contains("Enigma Souls"), card());
        settings.set(EnigmaSouls.HUNTING_ONLY, true);
        assertEquals(List.of(), shapes());
    }

    @Test
    void anotherProfileDoesNotHunt() {
        newPlayer();
        feet = new Vec3(200, 71, 200);
        page();
        profile(2);
        assertFalse(values.get(EnigmaSouls.GUIDING).orElseThrow());
        assertEquals(List.of(), shapes());
    }

    @Test
    void uncheckedPlacesSaySo() {
        newPlayer();
        chat("SOUL! You unlocked an Enigma Soul!");
        feet = new Vec3(-15, 91, 92);
        chat("SOUL! You unlocked an Enigma Soul!");
        assertEquals(7, marks().size());
        assertEquals(1, shapes().stream().filter(Shape.Beam.class::isInstance).count());
        for (Shape shape : marks()) if (shape instanceof Shape.Label label) assertTrue(label.text().endsWith("Soul (not checked)"), label.text());
        assertTrue(card().contains("Soul (not checked)") && card().contains("Open the Rift Guide to see what you miss"), card());
    }

    private void zonePage(String zone, String... souls) {
        var items = new ArrayList<SlotItem>();
        for (String soul : souls) items.add(slot(items.size() + 1, "Enigma: " + soul, "✖ Not completed yet!"));
        game.accept(new Facts.MenuOpened(1, GameText.of(zone + " ➜ Enigma Souls"), 54));
        game.accept(new Facts.MenuContents(1, items));
        game.accept(new Facts.MenuClosed(1));
    }

    private void area(String name) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ " + name))));
        game.ticks(20);
    }

    private String labels() {
        return shapes().stream().filter(Shape.Label.class::isInstance).map(s -> ((Shape.Label) s).text())
                .collect(java.util.stream.Collectors.joining(", "));
    }

    @Test
    void zonesBehindTheFurthestOneWait() {
        newPlayer();
        settings.set(EnigmaSouls.MAX_MARKERS, 52L);
        zonePage("Wyld Woods", "Next to Enigma");
        zonePage("Village Plaza", "Horsing Around");
        assertTrue(labels().contains("Next to Enigma") && !labels().contains("Horsing Around"), labels());
        assertEquals(1L, values.get(EnigmaSouls.LATER).orElseThrow());
        assertTrue(card().contains("1 more further in"), card());
        settings.set(EnigmaSouls.VISITED_ONLY, false);
        assertTrue(labels().contains("Horsing Around"), labels());
        settings.set(EnigmaSouls.VISITED_ONLY, true);
        area("Village Plaza");
        assertTrue(labels().contains("Horsing Around"), labels());
        assertTrue(values.get(EnigmaSouls.LATER).isEmpty());
        area("Wyld Woods");
        game.warp("mini2B", "rift", "Apple", "00000000-0000-0000-0000-000000000001");
        area("Wyld Woods");
        assertTrue(labels().contains("Horsing Around"), "having been there lasts: " + labels());
        profile(2);
        area("Wyld Woods");
        zonePage("Wyld Woods", "Next to Enigma");
        zonePage("Village Plaza", "Horsing Around");
        assertFalse(labels().contains("Horsing Around"), "but not on another profile");
    }

    /** The sidebar often names a house or a cave instead of its zone. Where we know the zone, that is as good. */
    @Test
    void aPlaceInsideAZoneCountsAsTheZone() {
        newPlayer();
        settings.set(EnigmaSouls.MAX_MARKERS, 52L);
        zonePage("Wyld Woods", "Next to Enigma");
        zonePage("Village Plaza", "Horsing Around");
        zonePage("Mountaintop", "Ikrus");
        assertEquals(2L, values.get(EnigmaSouls.LATER).orElseThrow());
        area("Enigma's Crib");
        assertEquals(2L, values.get(EnigmaSouls.LATER).orElseThrow(), "a place we cannot put proves nothing");
        area("Barry Center");
        assertTrue(labels().contains("Horsing Around") && !labels().contains("Ikrus"), labels());
        assertEquals(1L, values.get(EnigmaSouls.LATER).orElseThrow());
        area("Cerebral Citadel");
        assertTrue(labels().contains("Ikrus"), labels());
        assertTrue(values.get(EnigmaSouls.LATER).isEmpty());
        assertEquals(0, SoulReach.reached("Wyld Woods"));
        assertEquals(1, SoulReach.reached("Mirrorverse"));
        assertEquals(5, SoulReach.reached("Stillgore Château"));
        assertEquals(0, SoulReach.reached("Barrier Street"), "its name may show in front of the barrier");
    }

    @Test
    void aZoneNotReachedIsBetterThanNothing() {
        newPlayer();
        zonePage("Mountaintop", "Ikrus");
        assertTrue(labels().contains("Ikrus"), labels());
        assertTrue(values.get(EnigmaSouls.LATER).isEmpty());
    }

    @Test
    void soulsWithoutTheirToolComeLast() {
        newPlayer();
        var events = game.kernel().events();
        events.post(new InventorySnapshot(Map.of()));
        feet = new Vec3(-108, 100, 123);
        zonePage("Wyld Woods", "Between Branches", "Next to Enigma");
        assertEquals("Next to Enigma Soul", values.get(EnigmaSouls.NEAREST).orElseThrow());
        assertTrue(labels().contains("Between Branches Soul · needs Silkwire Stick and 2 Larva Silk"), labels());
        events.post(new InventorySnapshot(Map.of(0, silk(1), 1, item("SILKWIRE_STICK", 1))));
        game.ticks(20);
        assertTrue(labels().contains("needs 2 Larva Silk"), "the stick is there, a wire takes two: " + labels());
        events.post(new InventorySnapshot(Map.of(0, silk(2))));
        game.ticks(20);
        assertTrue(labels().contains("needs Silkwire Stick"), "silk alone spans no wire: " + labels());
        events.post(new InventorySnapshot(Map.of(0, silk(2), 1, item("SILKWIRE_STICK", 1))));
        game.ticks(20);
        assertFalse(labels().contains("needs"), labels());
    }

    private static SkyblockItem silk(int count) { return item("LARVA_SILK", count); }

    private static SkyblockItem item(String id, int count) {
        return new SkyblockItem(id, Optional.empty(), id, List.of(), count,
                Optional.empty(), "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    /** A renamed soul or zone would lose its place in the order without a word. */
    @Test
    void theOrderKnowsEverySoulAndZone() {
        var names = SoulCatalog.BUNDLED.souls().stream().map(SoulCatalog.Soul::name).toList();
        for (String soul : SoulReach.souls()) assertTrue(names.contains(soul), soul);
        for (var soul : SoulCatalog.BUNDLED.souls())
            assertTrue(SoulReach.stage(soul.zone()) > 0 || List.of("Wyld Woods", "Black Lagoon").contains(soul.zone()), soul.zone());
        assertEquals(6, SoulReach.stage("Mountaintop"));
        for (String broken : List.of("", "7", "-1", "x", "11")) assertEquals(0, SoulReach.parse(broken));
        assertEquals(6, SoulReach.parse("6"));
    }

    private static SlotItem slot(int slot, String name, String status) {
        return new SlotItem(slot, "minecraft:player_head", null, 1, GameText.of(name),
                List.of(GameText.of(status), GameText.of("Rift Guide")));
    }

    @Test
    void zoneFromGuideLinkAndTrailingYet() {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ Wyld Woods"))));
        game.accept(new Facts.MenuOpened(1, GameText.of("Rift Guide ➜ Enigma Souls"), 54));
        game.accept(new Facts.MenuContents(1, List.of(slot(1, "Go Back", "To Rift Guide ➜ Wyld Woods"),
                slot(2, "Enigma: Tough Bark", "✖ Not completed yet!"),
                slot(3, "Enigma: Woods Flower Pot", "✖ Not completed yet!"))));
        assertEquals(2L, values.get(EnigmaSouls.ZONE_LEFT).orElseThrow());
    }

    @Test
    void guideChecklistAndMarks() {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ Wyld Woods"))));
        assertEquals("Wyld Woods", values.get(SkyblockValues.AREA).orElse("empty"));
        game.accept(new Facts.MenuOpened(1, GameText.of("Wyld Woods ➜ Enigma Souls"), 54));
        game.accept(new Facts.MenuContents(1, List.of(slot(1, "✔ Enigma: Tough Bark", "Completed!"),
                slot(2, "Enigma: B", "Not Found"), slot(3, "Enigma: D", "✖ Not completed"))));
        var menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        var title = EnigmaPatterns.TITLE.compiled().matcher(menu.title());
        assertTrue(title.matches());
        assertEquals("Wyld Woods", title.group("zone"));
        var marks = game.services().slotOverlays();
        assertTrue(marks.menuSlotDecoration(menu.item(1).orElseThrow(), menu).isEmpty());
        assertEquals("●", marks.menuSlotDecoration(menu.item(2).orElseThrow(), menu).orElseThrow().text().orElseThrow());
        assertEquals("?", marks.menuSlotDecoration(menu.item(3).orElseThrow(), menu).orElseThrow().text().orElseThrow());
        assertTrue(game.hud().widgets().contains(Id.of("world.enigma_souls")));
        assertEquals(1L, values.get(EnigmaSouls.FOUND).orElseThrow());
        assertEquals(51L, values.get(EnigmaSouls.MISSING).orElseThrow());
        assertEquals(2L, values.get(EnigmaSouls.ZONE_LEFT).orElseThrow());
        assertTrue(finds.isEmpty());
        game.accept(new Facts.MenuClosed(1));
        profile(2);
        assertEquals(0L, values.get(EnigmaSouls.FOUND).orElseThrow());
        profile(1);
        assertEquals(1L, values.get(EnigmaSouls.FOUND).orElseThrow());
    }

    @Test
    void bindsAPlayerFindFromTwoGuideReadings() {
        feet = new Vec3(-50.5, 70.5, .5);
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ Wyld Woods"))));
        game.accept(new Facts.MenuOpened(1, GameText.of("Wyld Woods ➜ Enigma Souls"), 54));
        game.accept(new Facts.MenuContents(1, List.of(slot(1, "Enigma: D", "Not Found"))));
        game.accept(new Facts.MenuClosed(1));
        chat("SOUL! You unlocked an Enigma Soul!");
        game.accept(new Facts.MenuOpened(2, GameText.of("Wyld Woods ➜ Enigma Souls"), 54));
        game.accept(new Facts.MenuContents(2, List.of(slot(1, "Enigma: D", "Completed!"))));
        game.accept(new Facts.MenuClosed(2));
        assertEquals(0L, values.get(EnigmaSouls.ZONE_LEFT).orElse(-1L), settings.get(EnigmaSouls.LEARNED));
        assertTrue(settings.get(EnigmaSouls.LEARNED).contains("Wyld Woods|D|-51,70,0|LEARNED"));
        profile(2);
        assertEquals("D Soul", values.get(EnigmaSouls.NEAREST).orElseThrow());
    }

    @Test
    void cleanupAndLiveSettings() {
        settings.set(EnigmaSouls.BEAM, false);
        assertEquals(4, marks().size());
        settings.set(EnigmaSouls.MARKERS, false);
        assertTrue(shapes().isEmpty());
        settings.set(EnigmaSouls.MARKERS, true);
        island("hub");
        assertTrue(shapes().isEmpty());
        assertTrue(game.services().waypoints().on("rift").isEmpty());
        island("rift");
        assertFalse(shapes().isEmpty());
        settings.set(Setting.toggle("world.enigma_souls.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(shapes().isEmpty());
        assertTrue(game.services().waypoints().on("rift").isEmpty());
        assertTrue(values.get(EnigmaSouls.FOUND).isEmpty());
    }

    @Test
    void countWithoutPositionAndOneCompletion() {
        feet = null;
        chat("You have found 51/52 Souls in the Rift Dimension!");
        chat("SOUL! You unlocked an Enigma Soul!");
        chat("You have found 52/52 Souls in the Rift Dimension!");
        assertFalse(finds.getFirst().containsKey("x"));
        assertEquals(List.of(Map.of("total", 52L)), complete);
        assertTrue(shapes().isEmpty());
    }
}
