package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.AreaGuide.TARGET;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.features.world.AreaAtlas.Point;
import io.github.maltenn.skyblockultimate.features.world.AreaPlaces.Kind;
import io.github.maltenn.skyblockultimate.features.world.AreaPlaces.Place;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The seven Safari Bells, one after the other, on the ways that come with the mod. */
class AreaRoundTest {
    private static final Vec3 SPAWN = middle(place("Safari Manager").points().getFirst());

    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private Vec3 feet = SPAWN;
    private long now;
    private final List<String> lines = new ArrayList<>();
    private final List<Boolean> active = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        settings = game.kernel().settings();
        settings.set(GuideLine.NOTIFY, true);
        values = game.kernel().services().get(Values.class);
        values.observe(ValueKey.of("sbu.alert.line", String.class), line -> line.ifPresent(lines::add));
        values.observe(GuideLine.ACTIVE, on -> active.add(on.orElse(false)));
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.ofNullable(feet); }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        warp("safari");
    }

    @AfterEach
    void clean() { assertEquals(List.of(), game.errors()); }

    private static Place place(String name) {
        return AreaPlaces.on("safari").stream().filter(p -> p.name().equals(name)).findFirst().orElseThrow();
    }

    private static Vec3 middle(Point p) { return new Vec3(p.x() + .5, p.y(), p.z() + .5); }

    private void warp(String mode) {
        game.warp("mini2B", mode, "Apple", "00000000-0000-0000-0000-000000000001");
        feet = SPAWN;
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("⏣ Critter Safari"))));
        for (int i = 0; i < 5; i++) tick();
        active.clear();
    }

    private void tick() {
        now += 1000;
        game.ticks(20);
    }

    private String run(String input) {
        var reply = game.services().modCommands().run("area " + input);
        assertTrue(reply.done(), reply.text());
        return reply.text();
    }

    private Vec3 led() {
        List<Waypoint> marks = game.services().waypoints().on("safari");
        assertEquals(1, marks.size());
        return new Vec3(marks.getFirst().x() + .5, marks.getFirst().y(), marks.getFirst().z() + .5);
    }

    private boolean leads() { return values.get(TARGET).isPresent(); }

    private List<Vec3> finish() {
        var visited = new ArrayList<Vec3>();
        while (leads()) {
            tick();
            visited.add(feet = led());
            game.ticks(1);
            assertTrue(visited.size() <= 7);
        }
        return visited;
    }

    @Test
    void aRoundIsMoreThanOneThing() {
        int rounds = 0;
        for (String island : AreaPlaces.islands()) for (Place place : AreaPlaces.on(island)) {
            if (place.kind() != Kind.ROUND) continue;
            rounds++;
            assertTrue(place.points().size() > 1, place.name());
        }
        assertTrue(rounds > 20);
        assertEquals(7, place("Safari Bells").points().size());
        assertEquals(5, AreaPlaces.on("crimson_isle").stream().filter(p -> p.name().equals("Crimson Minibosses")).findFirst().orElseThrow().points().size());
    }

    @Test
    void skipsOneAndGoesBack() {
        assertEquals("No round is running", run("skip"));
        assertEquals("No round is running", run("back"));
        run("safari bells");
        tick();
        Vec3 first = led();
        assertEquals("Nothing to go back to", run("back"));
        assertEquals("", run("skip"));
        Vec3 second = led();
        assertNotEquals(first, second);
        assertEquals(List.of(), lines);
        // The skipped one leads again, until it is reached.
        assertEquals("", run("back"));
        for (int i = 0; i < 5; i++) tick();
        assertEquals(first, led());
        feet = first;
        game.ticks(1);
        assertEquals(List.of("Safari Bells 1 of 7"), lines);
        assertNotEquals(first, led());
        assertEquals("Nothing to go back to", run("back"), "the player stands at it");
        run("skip");
        assertEquals(5, finish().size());
        assertEquals("Safari Bells · 6 of 7 visited", lines.getLast());
    }

    @Test
    void skippingTheLastOneEndsTheRound() {
        run("safari bells");
        for (int i = 0; i < 6; i++) assertEquals("", run("skip"));
        assertEquals("Safari Bells · 0 of 7 visited", run("skip"));
        assertFalse(leads());
        assertTrue(game.services().waypoints().on("safari").isEmpty());
    }

    /** He runs to his next place once clicked, so the nearest one is no use. */
    @Test
    void spotIsFollowedInHisOwnOrder() {
        warp("mining_1");
        var places = AreaPlaces.on("gold_mine").stream().filter(p -> p.name().equals("Spot's Places")).findFirst().orElseThrow()
                .points().stream().map(AreaRoundTest::middle).toList();
        assertEquals(10, places.size());
        assertEquals(new Vec3(14.5, 88, -282.5), places.getFirst());
        // Beside the sixth one: it neither counts nor comes first.
        feet = places.get(5);
        assertEquals("All 10, one after the other. /sbu area skip, back or off", run("spot"));
        assertEquals(List.of(), lines);
        var seen = new ArrayList<Vec3>();
        for (int i = 0; i < 10; i++) {
            tick();
            var marks = game.services().waypoints().on("mining_1");
            assertEquals(1, marks.size(), () -> seen + " " + lines);
            var mark = marks.getFirst();
            seen.add(feet = new Vec3(mark.x() + .5, mark.y(), mark.z() + .5));
            if (i == 3) {
                // Went on too early: back to the one before.
                game.ticks(1);
                run("skip");
                run("back");
                tick();
            } else game.ticks(1);
        }
        assertEquals(places, seen);
        assertEquals("Spot's Places · all 10 visited", lines.getLast());
    }

    @Test
    void theEndIsSaidWithoutArrivedNotices() {
        settings.set(GuideLine.NOTIFY, false);
        run("safari bells");
        finish();
        assertEquals(List.of("Safari Bells · all 7 visited"), lines);
    }

    @Test
    void soulsAndRelicsPointToTheirOwnGuides() {
        assertTrue(game.services().modCommands().run("area relics").text().contains("/sbu relics"));
        assertTrue(game.services().modCommands().run("area fairy souls").text().contains("/sbu settings souls"));
        assertTrue(game.services().modCommands().run("area montezuma pieces").text().contains("/sbu montezuma"));
        assertTrue(game.services().modCommands().run("area wooden buttons").text().contains("guide of their own"));
    }

    @Test
    void visitsAllSevenOnceEach() {
        assertEquals("All 7, one after the other. /sbu area skip, back or off", run("safari bell"));
        assertEquals(List.of(true), active);
        var visited = finish();
        assertEquals(7, new LinkedHashSet<>(visited).size());
        assertEquals(List.of("Safari Bells 1 of 7", "Safari Bells 2 of 7", "Safari Bells 3 of 7", "Safari Bells 4 of 7",
                "Safari Bells 5 of 7", "Safari Bells 6 of 7", "Safari Bells · all 7 visited"), lines);
        // One line all the way: a hunt that waits for it did not begin in between.
        assertEquals(List.of(true, false), active);
        assertTrue(game.services().waypoints().on("safari").isEmpty());
        int tasks = game.kernel().scheduler().pending();
        feet = visited.getFirst();
        for (int i = 0; i < 5; i++) tick();
        assertTrue(game.kernel().scheduler().pending() <= tasks);
        assertEquals(7, lines.size());
        assertEquals("No line to end. Pick a place with /sbu area", run("off"));
        // Asked again, all seven count again.
        feet = SPAWN;
        run("safari bell");
        assertEquals(7, finish().size());
    }

    @Test
    void aBellPassedOnTheWayCounts() {
        run("safari bell");
        tick();
        Vec3 first = led();
        Vec3 other = place("Safari Bells").points().stream().map(AreaRoundTest::middle).filter(p -> !p.equals(first)).toList().getLast();
        feet = other;
        tick();
        assertEquals(List.of("Safari Bells 1 of 7"), lines);
        assertNotEquals(other, led());
        assertTrue(run("near").matches("To Safari Bells · ~?\\d+ m · 1 of 7 visited · .*"), run("near"));
        // Standing there longer says nothing more.
        for (int i = 0; i < 5; i++) tick();
        assertEquals(1, lines.size());
        var rest = finish();
        assertEquals(6, rest.size());
        assertFalse(rest.contains(other));
        assertEquals("Safari Bells · all 7 visited", lines.getLast());
        assertEquals(7, lines.size());
    }

    @Test
    void beginsAtABellAndGoesOnFromThere() {
        feet = middle(place("Safari Bells").points().get(3));
        run("safari bell");
        assertEquals(List.of("Safari Bells 1 of 7"), lines);
        assertNotEquals(feet, led());
        assertEquals(6, finish().size());
    }

    @Test
    void offInTheMiddleAndAnotherLineEndIt() {
        run("safari bell");
        feet = led();
        game.ticks(1);
        assertEquals("", run("off"));
        assertFalse(leads());
        for (int i = 0; i < 5; i++) {
            feet = middle(place("Safari Bells").points().get(i));
            tick();
        }
        assertFalse(leads());
        assertEquals(1, lines.size());

        feet = SPAWN;
        run("safari bell");
        run("archie");
        for (int i = 0; i < 5; i++) tick();
        assertEquals("Archie", values.get(TARGET).orElseThrow());
        assertEquals(1, lines.size());
    }

    @Test
    void aWarpEndsItAndALandingBeginsIt() {
        run("safari bell");
        feet = led();
        game.ticks(1);
        warp("hub");
        assertFalse(leads());
        warp("safari");
        assertFalse(leads(), "it does not come back by itself");
        warp("hub");
        assertEquals("Safari Bells is on another island · /warp safari", run("safari bell"));
        lines.clear();
        warp("safari");
        assertTrue(leads());
        assertEquals(7, finish().size());
        assertEquals(7, lines.size());
    }

    @Test
    void settingsOfTheGuideLineCount() {
        settings.set(GuideLine.CLEAR, false);
        settings.set(GuideLine.NOTIFY, false);
        run("safari bell");
        for (int i = 0; i < 7; i++) {
            tick();
            feet = led();
            game.ticks(1);
        }
        assertEquals(List.of("Safari Bells · all 7 visited"), lines, "only the end is said");
        // The player keeps lines after arrival. It stays at the last bell and starts nothing again.
        Vec3 last = led();
        feet = SPAWN;
        for (int i = 0; i < 5; i++) tick();
        assertEquals(last, led());
        run("off");

        settings.set(GuideLine.CLEAR, true);
        settings.set(Setting.toggle("world.walked_paths.enabled", true), false);
        game.kernel().features().refresh();
        run("safari bell");
        assertEquals(7, finish().size(), "in straight lines too");

        run("safari bell");
        settings.set(Setting.toggle("world.guide_line.enabled", true), false);
        game.kernel().features().refresh();
        for (int i = 0; i < 5; i++) tick();
        assertFalse(leads());
    }
}
