package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.testkit.SafeMarks;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockCube;
import io.github.maltenn.skyblockultimate.api.world.PathHit;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.TargetBlock;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlocks;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OrderedRouteTest {
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private Waypoints points;
    private Vec3 feet;
    private long now;
    private final List<Map<String, Object>> hits = new ArrayList<>();
    private final List<Map<String, Object>> laps = new ArrayList<>();
    private final List<Map<String, Object>> finishes = new ArrayList<>();

    @BeforeEach
    void setup(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().settings();
        values = game.kernel().services().get(Values.class);
        points = game.kernel().services().get(Waypoints.class);
        var triggers = game.kernel().services().get(Triggers.class);
        triggers.listen(OrderedRoute.REACHED, hits::add);
        triggers.listen(OrderedRoute.LAP_EVENT, laps::add);
        triggers.listen(OrderedRoute.FINISH_EVENT, finishes::add);
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.ofNullable(feet); }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        lobby("mini1A");
        assertEquals(0L, values.get(OrderedRoute.ROUTES).orElseThrow());
        for (int i = 1; i <= 4; i++) points.put("hub", new Waypoint("gem " + i, i * 10, 70, 0, -1));
        points.put("hub", new Waypoint("Bank", 80, 70, 0, -1));
    }

    @AfterEach
    void quiet() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertTrue(game.alerts().isEmpty(), game.alerts().toString());
    }

    private void shaft(String id, String kind) {
        game.accept(new Facts.Location(id, "SKYBLOCK", null, "mineshaft", null));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/17/26 " + id.replace("mini", "m") + (kind.isEmpty() ? "" : " " + kind)))));
        game.ticks(20);
    }

    @Test
    void aHiddenRouteDoesNotCount() {
        for (var stop : points.savedOn("hub")) if (stop.name().startsWith("gem")) points.put("hub", stop.shown(false));
        game.ticks(2);
        assertEquals(0L, values.get(OrderedRoute.ROUTES).orElseThrow());
        settings.set(OrderedRoute.ROUTE, "gem");
        game.ticks(2);
        assertEquals(1L, values.get(OrderedRoute.ROUTES).orElseThrow(), "one the player names still runs");
    }

    @Test
    void aRouteNamedLikeTheShaftStartsInThatKindOnly() {
        for (int i = 1; i <= 3; i++) {
            points.put("mineshaft", new Waypoint("TOPA_1 " + i, i * 10, 70, 0, -1));
            points.put("mineshaft", new Waypoint("jade_2 left " + i, i * 10, 70, 5, -1));
        }
        // Not told the kind: only the player can say.
        feet = new Vec3(10, 70, 5);
        shaft("mini5E", "");
        assertTrue(values.get(OrderedRoute.NAME).isEmpty());
        game.services().modCommands().run("route use jade_2 left");
        assertEquals("jade_2 left", values.get(OrderedRoute.NAME).orElseThrow());
        game.services().modCommands().run("route auto");
        feet = new Vec3(200, 70, 0);
        shaft("mini2B", "TOPA_1");
        assertEquals("TOPA_1", values.get(OrderedRoute.NAME).orElseThrow(), "however far away it begins");
        feet = new Vec3(10, 70, 5);
        shaft("mini3C", "RUBY_C");
        assertTrue(values.get(OrderedRoute.NAME).isEmpty(), "both belong to other maps");
        String answer = game.services().modCommands().run("route").text();
        assertTrue(answer.endsWith("Name one RUBY_C and it starts in every shaft of this kind"), answer);
        shaft("mini4D", "JADE_2");
        assertEquals("jade_2 left", values.get(OrderedRoute.NAME).orElseThrow(), "the nearest of its kind");
    }

    @Test
    void aRouteSavedInAShaftComesBackWithThatKindOnly() {
        settings.set(OrderedRoute.ROUTE, "gem");
        points.put("mineshaft", new Waypoint("old 1", 5, 5, 5, -1));
        points.put("mineshaft", new Waypoint("old 2", 6, 5, 5, -1));
        feet = new Vec3(500, 70, 0);
        shaft("mini5E", "JASP_1");
        assertTrue(values.get(Id.of("ordered_route.card")).isEmpty(), "no word about a hub route");
        points.put("mineshaft", new Waypoint("vein 1", 60, 70, 0, -1));
        points.put("mineshaft", new Waypoint("vein 2", 400, 70, 0, -1));
        shaft("mini6F", "PERI_C");
        assertTrue(values.get(OrderedRoute.NAME).isEmpty());
        assertEquals(List.of("old 1", "old 2"), points.savedOn("mineshaft").stream().map(Waypoint::name).toList());
        shaft("mini7G", "JASP_1");
        assertEquals("vein", values.get(OrderedRoute.NAME).orElseThrow(), "however far away");
        assertEquals(1L, values.get(OrderedRoute.STOP).orElseThrow(), "the first stop, though the second is nearer");
        visit(6, 2);
        assertEquals(2L, values.get(OrderedRoute.STOP).orElseThrow());
        lobby("mini1A");
        shaft("mini7G", "JASP_1");
        assertEquals(2L, values.get(OrderedRoute.STOP).orElseThrow(), "back in the same shaft it goes on");
        settings.set(OrderedRoute.ROUTE, "vein");
        feet = new Vec3(500, 70, 0);
        shaft("mini8H", "JASP_1");
        assertEquals(1L, values.get(OrderedRoute.STOP).orElseThrow(), "also one chosen by name");
    }

    @Test
    void aNewShaftNeverShowsTheOldKind() {
        shaft("mini2B", "TOPA_1");
        assertTrue(game.services().modCommands().run("route").text().contains("TOPA_1"));
        game.accept(new Facts.Location("mini3C", "SKYBLOCK", null, "mineshaft", null));
        assertFalse(game.services().modCommands().run("route").text().contains("TOPA_1"));
    }

    private void lobby(String id) {
        game.accept(new Facts.Location(id, "SKYBLOCK", null, "hub", null));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/17/26 " + id.replace("mini", "m")))));
    }

    private void visit(int i, int ticks) {
        feet = RouteWalkerTest.at(i);
        now += 2000;
        game.ticks(ticks);
    }

    private long beams() {
        return game.services().worldShapes().shapes().stream().filter(Shape.Beam.class::isInstance).count();
    }

    @Test
    void reservedRequiresExplicitChoice() {
        points.put("hub", new Waypoint("Race Test 1", 100, 70, 0, -1));
        points.put("hub", new Waypoint("Race Test 2", 110, 70, 0, -1));
        feet = new Vec3(100, 70, 0);
        game.ticks(20);
        assertTrue(values.get(OrderedRoute.NAME).isEmpty());
        settings.set(OrderedRoute.ROUTE, "Race Test");
        assertEquals("Race Test", values.get(OrderedRoute.NAME).orElseThrow());
    }

    @Test
    void walkCatchUpLapAndRestore() {
        visit(1, 10);
        assertEquals("gem", values.get(OrderedRoute.NAME).orElseThrow());
        assertEquals(2L, values.get(OrderedRoute.STOP).orElseThrow());
        assertEquals(4L, values.get(OrderedRoute.STOPS).orElseThrow());
        assertEquals("walk", hits.getFirst().get("how"));
        assertTrue(game.services().worldShapes().tagged().stream().anyMatch(group -> "route".equals(group.category())));
        assertEquals(2, beams());
        SafeMarks.check(game, 0x66FF99, Tone.SUCCESS);
        SafeMarks.check(game, 0xFFD166, Tone.WARNING);
        assertTrue(game.services().worldShapes().shapes().stream()
                .anyMatch(s -> s instanceof Shape.Label label && label.text().equals("Bank")));
        visit(3, 2);
        assertEquals("catch_up", hits.getLast().get("how"));
        assertEquals(1L, values.get(OrderedRoute.SKIPPED).orElseThrow());
        visit(4, 2);
        visit(1, 2);
        assertEquals(1L, values.get(OrderedRoute.LAP).orElseThrow());
        assertEquals(6L, values.get(OrderedRoute.LAP_SECONDS).orElseThrow());
        assertEquals(6L, laps.getFirst().get("best"));
        lobby("mini2B");
        visit(2, 10);
        assertEquals(0L, values.get(OrderedRoute.LAP).orElseThrow());
        lobby("mini1A");
        visit(1, 10);
        assertEquals(1L, values.get(OrderedRoute.LAP).orElseThrow());
        assertEquals(2L, values.get(OrderedRoute.STOP).orElseThrow());
    }

    @Test
    void aStopPutInOrTakenOutBehindYouLeavesTheTarget() {
        visit(1, 10);
        visit(2, 2);
        assertEquals(3L, values.get(OrderedRoute.STOP).orElseThrow());
        points.remove("hub", "gem 1");
        assertEquals(3L, values.get(OrderedRoute.STOP).orElseThrow());
        points.put("hub", new Waypoint("gem 1", 10, 70, 0, -1));
        assertEquals(3L, values.get(OrderedRoute.STOP).orElseThrow());
        points.remove("hub", "gem 3");
        assertEquals(4L, values.get(OrderedRoute.STOP).orElseThrow());
    }

    @Test
    void blocksInSightBetweenTwoStopsAreMarked() {
        var solid = new HashSet<>(List.of(new Vec3(14, 71, 0), new Vec3(16, 70, 0), new Vec3(17, 70, 0)));
        var hidden = new HashSet<>(List.of(new Vec3(16, 70, 0)));
        var grass = new Vec3(12, 71, 0);
        int[] asked = {0};
        game.services().setVisibleBlocks(new VisibleBlocks() {
            @Override public boolean available() { return true; }
            @Override public Optional<BlockCube> cube(Vec3 corner, int low, int high) {
                asked[0]++;
                boolean seen = corner.equals(grass) || solid.contains(corner) && !hidden.contains(corner);
                return Optional.of(new BlockCube(corner, seen ? List.of(new TargetBlock("minecraft:stone", corner)) : List.of()));
            }
            @Override public Optional<PathHit> pathHit(List<Vec3> points) {
                Vec3 a = points.getFirst(), b = points.getLast();
                var cell = new Vec3(Math.floor((a.x() + b.x()) / 2), Math.floor((a.y() + b.y()) / 2), Math.floor((a.z() + b.z()) / 2));
                assertFalse(hidden.contains(cell), "nothing is asked about a block out of sight");
                return solid.contains(cell) ? Optional.of(new PathHit(0, a, cell)) : Optional.empty();
            }
        });
        visit(1, 20);
        assertEquals(0, asked[0], "off by default");
        settings.set(OrderedRoute.BLOCKS, true);
        game.ticks(10);
        assertEquals(List.of(14.0, 17.0), marked());
        hidden.clear();
        solid.remove(new Vec3(14, 71, 0));
        game.ticks(10);
        assertEquals(List.of(16.0, 17.0), marked());
        lobby("mini2B");
        assertEquals(List.of(), marked());
        visit(1, 20);
        assertEquals(List.of(16.0, 17.0), marked());
        visit(2, 2);
        assertEquals(List.of(), marked(), "another pair of stops");
        settings.set(OrderedRoute.BLOCKS, false);
        int before = asked[0];
        game.ticks(20);
        assertEquals(before, asked[0]);
    }

    private List<Double> marked() {
        return game.services().worldShapes().shapes().stream().filter(Shape.Outline.class::isInstance)
                .map(Shape.Outline.class::cast).filter(o -> !o.throughWalls())
                .map(o -> Math.floor(o.box().center().x())).sorted().toList();
    }

    @Test
    void settingsAndOwnership() {
        visit(3, 10);
        settings.set(OrderedRoute.JUMP, 2L);
        assertEquals(2L, values.get(OrderedRoute.STOP).orElseThrow());
        assertEquals(0L, settings.get(OrderedRoute.JUMP));
        assertEquals("jump", hits.getLast().get("how"));
        settings.set(OrderedRoute.ROUTE, "nope");
        assertTrue(values.get(OrderedRoute.NAME).isEmpty());
        assertTrue(values.get(Id.of("ordered_route.card")).orElseThrow().toString().contains("No route \"nope\" here"));
        settings.set(OrderedRoute.JUMP, 3L);
        assertEquals(0L, settings.get(OrderedRoute.JUMP));
        settings.set(OrderedRoute.ROUTE, "GEM");
        points.remove("hub", "gem 3");
        assertEquals(3L, values.get(OrderedRoute.STOPS).orElseThrow());
        settings.set(OrderedRoute.BEAM, false);
        assertEquals(1, beams());
        settings.set(Setting.toggle("world.ordered_route.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(values.published().stream().noneMatch(id -> id.toString().contains("ordered_route.")));
        assertEquals(4, beams());
        assertEquals(12, game.services().worldShapes().shapes().size());
        assertTrue(game.services().worldShapes().tagged().stream().noneMatch(group -> "route".equals(group.category())));
    }

    @Test
    void farAwayAutoWaitsAndNamedRouteFinishes() {
        visit(10, 10);
        assertTrue(values.get(OrderedRoute.NAME).isEmpty());
        settings.set(OrderedRoute.LOOP, false);
        settings.set(OrderedRoute.ROUTE, "gem");
        visit(4, 2);
        assertTrue(values.get(OrderedRoute.FINISHED).orElseThrow());
        assertEquals(1, finishes.size());
        assertTrue(values.get(OrderedRoute.STOP).isEmpty());
        assertTrue(values.get(OrderedRoute.DISTANCE).isEmpty());
    }

    private String type(String text) {
        return game.services().modCommands().run(("route " + text).strip()).text();
    }

    @Test
    void typedRouteCommands() {
        assertEquals("Routes here: gem", type(""));
        assertEquals("No route is running. Start one with /sbu route use gem", type("next"));
        visit(1, 10);
        assertEquals("gem: stop 2 of 4", type(""));
        int before = hits.size();
        assertEquals("gem: stop 3 of 4", type("next"));
        assertEquals("jump", hits.getLast().get("how"));
        assertEquals(before + 1, hits.size());
        assertEquals("gem: stop 2 of 4", type("back"));
        assertEquals("gem: stop 4 of 4", type("skip 2"));
        assertEquals("gem: stop 2 of 4", type("jump 2"));
        assertEquals("This route has no stop 9 or later", type("jump 9"));
        assertEquals(0, values.get(OrderedRoute.SKIPPED).orElseThrow());
        assertEquals("Routes end at the last stop", type("loop"));
        type("jump 4");
        assertEquals("The route has no more stops that way", type("next"));
    }

    @Test
    void choosesRoutesByName() {
        for (int i = 1; i <= 2; i++) points.put("hub", new Waypoint("Race hub " + i, i * 10, 90, 0, -1));
        feet = new Vec3(500, 70, 0);
        game.ticks(10);
        assertEquals("No route \"ore\" here. Here: gem", type("ore"));
        assertEquals("", settings.get(OrderedRoute.ROUTE));
        assertEquals("gem: stop 4 of 4", type("GEM"));
        assertEquals("Race hub: stop 2 of 2", type("use race hub"));
        type("auto");
        assertEquals("", settings.get(OrderedRoute.ROUTE));
        assertTrue(game.services().modCommands().suggest("route u").contains("route use gem"));
    }

    @Test
    void copyCommandsKeepOriginalAndSurviveWarp() {
        var original = List.of(new Waypoint("Blue ore 10", 0, 0, 0, 1),
                new Waypoint("Blue ore 20", 10, 0, 10, 2),
                new Waypoint("Blue ore 30", 10, 0, 0, 3, Waypoint.Mark.OUTLINE),
                new Waypoint("Blue ore 40", 0, 0, 10, 4));
        assertTrue(points.append("hub", original));
        points.put("hub", new Waypoint("BLUE  Ore SHORT#99", 5, 5, 5, -1));
        var before = points.savedOn("hub");
        assertEquals("Saved Blue ore short 2: 48.28 to 40.00 blocks, 8.28 shorter", type("optimize blue ore"));
        var after = points.savedOn("hub");
        assertEquals(before, after.subList(0, before.size()));
        assertEquals(new Waypoint("Blue ore short 2 2", 10, 0, 0, 3, Waypoint.Mark.OUTLINE),
                after.get(before.size() + 1));
        assertTrue(type("optimize Blue ore short 2").contains("Nothing saved"));
        assertEquals(after, points.savedOn("hub"));
        assertEquals("Saved Blue ore check: 4 to 2 stops", type("structure Blue ore 2"));
        assertTrue(points.savedOn("hub").contains(new Waypoint("Blue ore check 2", 5, 0, 5, 3, Waypoint.Mark.OUTLINE)));
        String profile = "00000000-0000-0000-0000-000000000001";
        game.warp("mini2B", "mining_3", "Apple", profile);
        assertTrue(type("structure Blue ore 2").contains("No route"));
        assertTrue(points.savedOn("mining_3").isEmpty());
        game.warp("mini1A", "hub", "Apple", profile);
        assertTrue(type("").contains("Blue ore check"));
        assertTrue(points.savedOn("hub").containsAll(original));
    }

    @Test
    void reservedWordsCompletionAndInvalidAmounts() {
        for (String name : List.of("optimize", "structure")) {
            for (int i = 1; i <= 2; i++) points.put("hub", new Waypoint(name + " " + i, i, 0, 0, -1));
            type("use " + name);
            assertEquals(name, settings.get(OrderedRoute.ROUTE));
            var commands = game.services().modCommands();
            assertTrue(commands.suggest("route " + name.substring(0, 3)).contains("route " + name + " "));
            assertTrue(commands.suggest("route " + name + " g").stream()
                    .anyMatch(s -> s.strip().equals("route " + name + " gem")));
        }
        var before = points.savedOn("hub");
        for (String amount : List.of("-1", "0", "1", "4", "5", "1000", "2.5", ""))
            type("structure gem " + amount);
        assertEquals(before, points.savedOn("hub"));
    }

    @Test
    void maximumCopyAppearsInOneChangeWithWeightedLengths() {
        var source = new ArrayList<Waypoint>();
        for (int i = 1; i <= 999; i++)
            source.add(new Waypoint("Tall " + i, 0, i % 2, 0, i));
        assertTrue(points.append("hub", source));
        settings.set(OrderedRoute.HEIGHT_WEIGHT, 2.5);
        var sizes = new ArrayList<Integer>();
        points.onChange(() -> sizes.add(points.savedOn("hub").size()));
        assertEquals("Saved Tall short: 2495.00 to 5.00 blocks with climbing counted, 2490.00 shorter", type("optimize Tall"));
        assertEquals(List.of(2003), sizes);
        assertEquals(999, RouteBook.find(RouteBook.from(points.savedOn("hub")), "Tall short")
                .orElseThrow().stops().size());
        assertTrue(type("optimize Tall short").contains("Found no shorter loop in time"));
        assertEquals(1, sizes.size());
    }

    @Test
    void refusesWholeBatchWithOneSpaceLeft() {
        var fill = new ArrayList<Waypoint>();
        for (int i = points.savedOn("hub").size(); i < OrderedRoute.COPY_LIMIT - 1; i++)
            fill.add(new Waypoint("bank" + i, i, 0, 0, -1));
        assertTrue(points.append("hub", fill));
        var before = points.savedOn("hub");
        assertTrue(type("structure gem 2").contains("more would pass the limit of " + OrderedRoute.COPY_LIMIT));
        assertFalse(points.append("hub", List.of(new Waypoint("fresh", 1, 2, 3, -1),
                new Waypoint("BANK", 1, 2, 3, -1))));
        assertEquals(before, points.savedOn("hub"));
    }

    @Test
    void progressReturnsAfterAWarp() {
        visit(1, 10);
        for (int i : new int[] {2, 3, 4, 1}) visit(i, 2);
        assertEquals(1L, values.get(OrderedRoute.LAP).orElseThrow());
        game.warp("mini9Z", "dynamic", "Apple", "00000000-0000-0000-0000-000000000001");
        game.warp("mini1A", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        lobby("mini1A");
        visit(2, 10);
        assertEquals(1L, values.get(OrderedRoute.LAP).orElseThrow());
    }

    /** A visit has the same mode as your own island, and other ground. */
    @Test
    void yourIslandsWaypointsStayHomeOnAVisit() {
        for (int i = 1; i <= 4; i++) points.put("dynamic", new Waypoint("home " + i, i * 10, 70, 0, -1));
        game.accept(new Facts.Location("mini2A", "SKYBLOCK", null, "dynamic", null));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of()));
        game.ticks(5);
        assertEquals(1L, values.get(OrderedRoute.ROUTES).orElseThrow());
        assertFalse(game.services().worldShapes().shapes().isEmpty());
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK GUEST"), List.of()));
        game.ticks(5);
        assertEquals(0L, values.get(OrderedRoute.ROUTES).orElse(0L));
        assertEquals(List.of(), game.services().worldShapes().shapes());
    }
}
