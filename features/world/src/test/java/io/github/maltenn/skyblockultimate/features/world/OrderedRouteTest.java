package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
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
        assertEquals("No route is active. /sbu route use <name>", type("next"));
        visit(1, 10);
        assertEquals("gem: stop 2 of 4", type(""));
        int before = hits.size();
        assertEquals("gem: stop 3 of 4", type("next"));
        assertEquals("jump", hits.getLast().get("how"));
        assertEquals(before + 1, hits.size());
        assertEquals("gem: stop 2 of 4", type("back"));
        assertEquals("gem: stop 4 of 4", type("skip 2"));
        assertEquals("gem: stop 2 of 4", type("jump 2"));
        assertEquals("No stop 9 or later", type("jump 9"));
        assertEquals(0, values.get(OrderedRoute.SKIPPED).orElseThrow());
        assertEquals("Routes end at the last stop", type("loop"));
        type("jump 4");
        assertEquals("The route ends there", type("next"));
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
}
