package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

class MirrorRoutesTest {
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private Vec3 feet;
    private long now = 1000;
    private int reads;

    @BeforeEach void setup(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().settings();
        values = game.kernel().services().get(Values.class);
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() {
                reads++;
                return Optional.ofNullable(feet);
            }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        island("rift");
        area("Mirrorverse");
    }

    @AfterEach void quiet() {
        assertEquals(List.of(), game.errors());
        assertEquals(List.of(), game.alerts());
    }

    private void island(String id) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, id, null));
    }

    private void area(String name) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("\u23e3 " + name))));
    }

    private void visit(int x, int ticks) {
        feet = new Vec3(x + .5, 65, .5);
        now += 1000;
        game.ticks(ticks);
    }

    private void failLava() {
        game.accept(new Facts.Chat(GameText.of("EEK! THE LAVA OOFED YOU!"), false));
    }

    private List<Map<String, Object>> events(Id id) {
        List<Map<String, Object>> seen = new ArrayList<>();
        game.services().triggers().listen(id, seen::add);
        return seen;
    }

    private List<Shape> shapes() {
        return game.services().worldShapes().shapes();
    }

    @Test void learnThenGuideAndRestart() {
        settings.set(MirrorRoutes.BUNDLED, false);
        var learned = events(MirrorRoutes.LEARNED_EVENT);
        visit(12, 6);
        failLava();
        for (int i = 0; i <= 15; i += 3) visit(i, 8);
        visit(28, 8);
        assertEquals(List.of(Map.of("room", "lava_maze", "stops", 6L, "how", "run")), learned);
        assertTrue(settings.get(MirrorRoutes.LEARNED).startsWith("lava_maze:0,64,0;3,64,0"));
        area("West Village");
        area("Mirrorverse");
        var falls = events(MirrorRoutes.FALL);
        var done = events(MirrorRoutes.DONE);
        visit(0, 6);
        assertEquals("learned", values.get(MirrorRoutes.SOURCE).orElseThrow());
        assertEquals(2L, values.get(MirrorRoutes.STOP).orElseThrow());
        assertTrue(shapes().stream().anyMatch(Shape.Line.class::isInstance));
        assertTrue(game.services().worldShapes().tagged().stream().anyMatch(group -> "route".equals(group.category())));
        assertTrue(values.get(MirrorRoutes.CARD).isPresent());
        settings.set(MirrorRoutes.HUD, false);
        settings.set(MirrorRoutes.LINE, false);
        assertTrue(values.get(MirrorRoutes.CARD).isEmpty());
        assertFalse(shapes().stream().anyMatch(Shape.Line.class::isInstance));
        settings.set(MirrorRoutes.AHEAD, 0L);
        assertEquals(2, shapes().size());
        visit(6, 6);
        failLava();
        assertEquals(1L, values.get(MirrorRoutes.STOP).orElseThrow());
        assertEquals(1, falls.size());
        visit(0, 2);
        assertEquals(1L, values.get(MirrorRoutes.STOP).orElseThrow());
        for (int i = 0; i <= 15; i += 3) visit(i, 6);
        assertEquals(1, done.size());
        assertEquals(1L, done.getFirst().get("falls"));
        assertEquals(done.getFirst().get("seconds"), done.getFirst().get("best"));
        assertEquals(1L, values.get(MirrorRoutes.DONE_TOTAL).orElseThrow());
        assertEquals(1, learned.size());
        now += 5000;
        visit(15, 12);
        assertEquals(1, done.size());
        assertTrue(shapes().isEmpty());
    }

    private Set<Box> hidden() { return game.services().renderLimits().current().local().players(); }

    @Test void othersGoOnlyDuringARun() {
        settings.set(MirrorRoutes.LEARNED, "tubulator:0,64,0;3,64,0;6,64,0;9,64,0;12,64,0");
        assertTrue(hidden().isEmpty());
        visit(0, 6);
        assertEquals(1, hidden().size());
        assertTrue(hidden().iterator().next().contains(new Vec3(12, 65, 0)));
        settings.set(MirrorRoutes.HIDE_PLAYERS, false);
        assertTrue(hidden().isEmpty());
        settings.set(MirrorRoutes.HIDE_PLAYERS, true);
        assertEquals(1, hidden().size());
        area("West Village");
        assertTrue(hidden().isEmpty());
    }

    @Test void manualPair() {
        var learned = events(MirrorRoutes.LEARNED_EVENT);
        settings.set(MirrorRoutes.LEARN, false);
        settings.set(MirrorRoutes.RECORD, "tubulator");
        visit(1, 6);
        visit(4, 6);
        assertEquals("recording", values.get(MirrorRoutes.SOURCE).orElseThrow());
        settings.set(MirrorRoutes.RECORD, "off");
        assertEquals("tubulator:1,64,0;4,64,0", settings.get(MirrorRoutes.LEARNED));
        assertEquals(List.of(Map.of("room", "tubulator", "stops", 2L, "how", "record")), learned);
    }

    @Test void midRoomAndSilentReturn() {
        settings.set(MirrorRoutes.LEARNED, "tubulator:0,64,0;3,64,0;6,64,0;9,64,0;12,64,0");
        visit(6, 6);
        assertEquals(4L, values.get(MirrorRoutes.STOP).orElseThrow());
        visit(0, 2);
        assertEquals(1L, values.get(MirrorRoutes.FALLS).orElseThrow());
        assertEquals(1L, values.get(MirrorRoutes.STOP).orElseThrow());
    }

    @Test void stableStartAndShorterReplacement() {
        String original = "upside_down:0,64,0;3,64,0;6,64,0;9,64,0;12,64,0;15,64,0;18,64,0";
        settings.set(MirrorRoutes.LEARNED, original);
        var learned = events(MirrorRoutes.LEARNED_EVENT);
        game.accept(new Facts.Chat(GameText.of("OH NO! THE LAVA OOFED YOU BACK TO THE START!"), false));
        visit(0, 10);
        assertEquals(1L, values.get(MirrorRoutes.STOP).orElseThrow());
        for (int x : List.of(0, 3, 6, 12, 15, 18)) visit(x, 6);
        assertEquals(original, settings.get(MirrorRoutes.LEARNED));
        visit(30, 6);
        assertEquals(original.replace("9,64,0;", ""), settings.get(MirrorRoutes.LEARNED));
        assertEquals(1, learned.size());
    }

    @Test void noProgressWhileStationaryOnAdjacentBlocks() {
        settings.set(MirrorRoutes.LEARNED, "lava_maze:0,64,0;1,64,0;2,64,0");
        visit(0, 20);
        assertEquals(2L, values.get(MirrorRoutes.STOP).orElseThrow());
        assertEquals(0L, values.get(MirrorRoutes.DONE_TOTAL).orElseThrow());
    }

    @Test void emptyAndOutside() {
        settings.set(MirrorRoutes.BUNDLED, false);
        visit(0, 6);
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(MirrorRoutes.ROOM).isEmpty());
        settings.set(MirrorRoutes.LEARNED, "lava_maze:0,64,0;3,64,0");
        visit(0, 6);
        assertFalse(shapes().isEmpty());
        area("West Village");
        outside();
        island("hub");
        area("Mirrorverse");
        outside();
    }

    private void outside() {
        int before = reads;
        failLava();
        visit(0, 6);
        assertEquals(before, reads);
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(MirrorRoutes.ROOM).isEmpty());
        assertTrue(values.get(MirrorRoutes.CARD).isEmpty());
    }

    @Test void joiningPartwayNeverSetsTheBest() {
        settings.set(MirrorRoutes.LEARNED, "tubulator:0,64,0;3,64,0;6,64,0;9,64,0;12,64,0");
        for (int x : List.of(6, 9, 12)) visit(x, 6);
        assertEquals(1L, values.get(MirrorRoutes.DONE_TOTAL).orElseThrow());
        assertEquals(0, game.services().trackers().tracker(Id.of("world_mirror")).total("best_ms.tubulator"));
    }

    private void stand(Vec3 where) {
        feet = where;
        now += 500;
        game.ticks(6);
    }

    /** Stands on the middle of every bundled platform of a room, from {@code first} to {@code last}. */
    private void walk(MirrorRoom room, int first, int last) {
        double half = MirrorCatalog.BUNDLED.layout(room).size() / 2.0;
        var stops = MirrorCatalog.BUNDLED.book().route(room).orElseThrow().stops();
        for (var stop : stops.subList(first - 1, last)) {
            var p = stop.waypoint();
            stand(new Vec3(p.x() + half, p.y() + 1, p.z() + half));
        }
    }

    @Test void firstVisitGuidesEveryRoomToItsEnd() {
        assertTrue(shapes().isEmpty());
        var done = events(MirrorRoutes.DONE);
        for (var room : MirrorRoom.values()) {
            int size = MirrorCatalog.BUNDLED.book().size(room);
            for (int n = 1; n <= size; n++) {
                walk(room, n, n);
                assertEquals(Math.min(n + 1, size), values.get(MirrorRoutes.STOP).orElseThrow(), room + " " + n);
                assertEquals("bundled", values.get(MirrorRoutes.SOURCE).orElseThrow());
            }
            assertEquals(room.id(), done.getLast().get("room"));
            now += 5000;
        }
        assertEquals(3, done.size());
        // A clean run on our way is no reason to keep a second one.
        stand(new Vec3(-250, 60, -100));
        assertEquals("", settings.get(MirrorRoutes.LEARNED));
    }

    @Test void theCraftRoomBesideTheMazeStaysQuiet() {
        for (double z = -127; z <= -107; z++) {
            stand(new Vec3(-108.5, 52, z));
            assertTrue(shapes().isEmpty());
            assertTrue(values.get(MirrorRoutes.CARD).isEmpty());
        }
    }

    @Test void aShortcutCarriesOnWhereItLands() {
        walk(MirrorRoom.UPSIDE_DOWN, 1, 4);
        assertTrue(shapes().stream().anyMatch(s -> s instanceof Shape.Label label && label.text().equals("Shortcut")));
        walk(MirrorRoom.UPSIDE_DOWN, 11, 11);
        assertEquals(12L, values.get(MirrorRoutes.STOP).orElseThrow());
    }

    @Test void ownWayWinsAndTheBuiltInOneComesBack() {
        var tracker = game.services().trackers().tracker(Id.of("world_mirror"));
        tracker.replace("best_ms.tubulator", 9000);
        String own = "tubulator:-302,0,-107;-304,2,-107;-306,4,-103;-308,6,-105;-304,8,-109;-300,10,-111";
        settings.set(MirrorRoutes.LEARNED, own);
        walk(MirrorRoom.TUBULATOR, 1, 1);
        assertEquals("learned", values.get(MirrorRoutes.SOURCE).orElseThrow());
        assertEquals(6L, values.get(MirrorRoutes.STOPS).orElseThrow());
        assertEquals(9L, values.get(MirrorRoutes.BEST_SECONDS).orElseThrow());
        settings.set(MirrorRoutes.OWN, false);
        walk(MirrorRoom.TUBULATOR, 1, 1);
        assertEquals("bundled", values.get(MirrorRoutes.SOURCE).orElseThrow());
        assertEquals(33L, values.get(MirrorRoutes.STOPS).orElseThrow());
        assertEquals(0L, values.get(MirrorRoutes.BEST_SECONDS).orElseThrow());
        walk(MirrorRoom.TUBULATOR, 2, 33);
        long bundled = values.get(MirrorRoutes.BEST_SECONDS).orElseThrow();
        assertTrue(bundled > 0 && bundled != 9);
        assertEquals(own, settings.get(MirrorRoutes.LEARNED));
        settings.set(MirrorRoutes.OWN, true);
        walk(MirrorRoom.TUBULATOR, 1, 1);
        assertEquals(9L, values.get(MirrorRoutes.BEST_SECONDS).orElseThrow());
    }

    @Test void anOldBestSurvivesAVisitThatStartsWithAFall() {
        var tracker = game.services().trackers().tracker(Id.of("world_mirror"));
        tracker.replace("best_ms.lava_maze", 1000);
        settings.set(MirrorRoutes.LEARNED, "lava_maze:0,64,0;3,64,0;6,64,0;9,64,0;12,64,0;15,64,0");
        feet = new Vec3(200, 65, 0);
        game.ticks(4);
        failLava();
        for (int x = 0; x <= 15; x += 3) visit(x, 12);
        assertEquals(1L, values.get(MirrorRoutes.DONE_TOTAL).orElseThrow());
        assertEquals(1L, values.get(MirrorRoutes.BEST_SECONDS).orElseThrow());
    }

    @Test void recordingAWayPutsItInUse() {
        settings.set(MirrorRoutes.OWN, false);
        settings.set(MirrorRoutes.RECORD, "tubulator");
        visit(1, 6);
        visit(4, 6);
        settings.set(MirrorRoutes.RECORD, "off");
        assertTrue(settings.get(MirrorRoutes.OWN));
        visit(20, 2);
        visit(1, 6);
        assertEquals("learned", values.get(MirrorRoutes.SOURCE).orElseThrow());
    }
}
