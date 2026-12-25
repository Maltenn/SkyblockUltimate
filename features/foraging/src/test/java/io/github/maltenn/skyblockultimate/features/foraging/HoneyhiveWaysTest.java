package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.command.FeatureKeyPressed;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.AskedLine;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The line to the next hive, over the ways of Torrhus Canyon that come with the mod. */
class HoneyhiveWaysTest {
    private static final String APPLE = "11111111-1111-1111-1111-111111111111";
    private static final int GREEN = 0xFF55FF55, GREY = 0xFFAAAAAA;
    private static final List<Vec3> PLACES = HuntPlaces.of("honeyhive");

    private final FakeSurvey sight = new FakeSurvey();
    private ReplayHarness game;
    private Values values;
    private WalkedPaths paths;
    private Subscription learning, mapped;
    private Vec3 feet = foot(PLACES.getFirst());
    private long now;

    @BeforeEach void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), new ModuleDescriptor(module.id(),
                module.dependsOn(), module.features().stream().filter(f -> f.id().equals(Id.of("foraging.honeyhive"))).toList()));
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(feet); }
            @Override public Optional<Look> look() { return Optional.of(new Look(0, 0)); }
        });
        game.services().setVisibleBlocks(sight);
        values = game.kernel().services().get(Values.class);
        paths = game.kernel().services().get(WalkedPaths.class);
        learning = paths.learn(Id.of("test.paths"));
        mapped = paths.mapped(Id.of("test.paths"));
        warp("foraging_3");
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void warp(String mode) {
        game.warp("mini1A", mode, "Apple", APPLE);
        second();
    }

    private void second() {
        now += 1000;
        game.ticks(20);
    }

    private static Vec3 foot(Vec3 place) { return place.add(.5, 0, .5); }
    /** A hive on a tree beside a listed place. */
    private static Vec3 hive(int place) { return PLACES.get(place).add(1, 3, 1); }

    /** Seen full once, out of sight after that. */
    private void full(int... places) {
        sight.see(Honeyhives.NEST, "minecraft:air", 5, Arrays.stream(places).mapToObj(HoneyhiveWaysTest::hive).toArray(Vec3[]::new));
        second();
        sight.sighted = List.of();
        second();
    }

    private void loot(Vec3 hive) {
        game.kernel().events().post(new BlockUsed(Honeyhives.NEST, hive, now));
        game.accept(new Facts.Chat(GameText.of(HivePatterns.LOOT.examples().getFirst()), false));
    }

    private void read(int times) {
        for (int i = 0; i < times; i++) game.accept(new Facts.Entities("Me", feet.x(), feet.y(), feet.z(), List.of()));
    }

    private List<Shape> marks() { return game.services().worldShapes().shapes(); }

    private List<Shape> way() {
        return marks().stream().filter(s -> s instanceof Shape.Line || s instanceof Shape.Guide).toList();
    }

    private Optional<Vec3> beam() {
        var beams = marks().stream().filter(Shape.Beam.class::isInstance).toList();
        assertTrue(beams.size() <= 1);
        return beams.stream().map(s -> ((Shape.Beam) s).base().add(-.5, -.5, -.5)).findFirst();
    }

    private String card() { return HiveCard.render(values).toString(); }

    /** Line, beam, card and value agree. Returns the hive or place. */
    private Vec3 led(int argb) {
        var way = way();
        assertTrue(way.size() > 1, "a line");
        assertTrue(way.getFirst() instanceof Shape.Guide g && !g.throughWalls());
        assertTrue(way.stream().noneMatch(s -> s instanceof Shape.Line l && (l.throughWalls() || (l.argb() ^ argb) << 8 != 0)));
        assertTrue(game.services().worldShapes().tagged().stream()
                .anyMatch(group -> "route".equals(group.category()) && group.shapes().equals(way)));
        var beam = beam().orElseThrow();
        if (way.size() < 48) assertTrue(((Shape.Line) way.getLast()).to().distanceTo(beam) <= 6, "it ends within reach");
        if (argb == GREEN) {
            assertEquals(beam.distanceTo(feet), values.get(Honeyhives.NEAREST).orElseThrow(), .06);
            assertTrue(card().contains("Next hive"));
        } else {
            assertTrue(values.get(Honeyhives.NEAREST).isEmpty());
            assertTrue(card().contains("Look at"));
        }
        return beam;
    }

    /** On foot along the line. The choice must hold until the end. */
    private void walk(Vec3 target) {
        for (int step = 0; step < 600 && way().size() > 1; step++) {
            var way = way();
            var first = ((Shape.Guide) way.getFirst()).to().add(0, -.6, 0);
            feet = feet.distanceTo(first) > 1 ? first
                    : ((Shape.Line) way.get(1)).to().add(0, way.size() == 2 ? 0 : -.6, 0);
            second();
            assertEquals(target, beam().orElseThrow(), "it holds");
        }
        assertEquals(List.of(), way(), "it arrives");
        assertTrue(feet.distanceTo(target) <= 7, "within reach: " + feet + " " + target);
    }

    @Test void aLootStartsARoundOverTheReadyHives() {
        full(0, 1, 2, 3, 4, 5, 6, 7);
        assertEquals(List.of(), way(), "nobody collects");
        loot(hive(0));
        second();
        var seen = new HashSet<Vec3>(Set.of(hive(0)));
        for (int i = 0; i < 7; i++) {
            var next = led(GREEN);
            assertTrue(seen.add(next), "not one that was emptied");
            walk(next);
            loot(next);
            second();
        }
        assertEquals(8, seen.size());
        assertEquals(List.of(), way(), "nothing left");
        assertTrue(beam().isEmpty());
        assertTrue(game.services().worldShapes().tagged().stream().allMatch(g -> g.shapes().isEmpty() || !"route".equals(g.category())));
    }

    @Test void restsHalfAnHourAfterTheLastLoot() {
        full(1, 2);
        assertEquals(List.of(), way());
        assertFalse(card().contains("Next hive"));
        loot(hive(0));
        second();
        led(GREEN);
        now += 29 * 60_000;
        second();
        led(GREEN);
        now += 60_000;
        second();
        assertEquals(List.of(), way());
        assertTrue(card().contains("Nearest"));
    }

    @Test void listedPlacesWhenNothingIsReadyThenAReadyHiveComesFirst() {
        loot(hive(0));
        second();
        var first = led(GREY);
        assertTrue(PLACES.contains(first));
        walk(first);
        read(10);
        second();
        var next = led(GREY);
        assertNotEquals(first, next);
        int other = PLACES.indexOf(next) == 3 ? 7 : 3;
        full(other);
        assertEquals(hive(other), led(GREEN));
        loot(hive(other));
        second();
        led(GREY);
        warp("foraging_3");
        assertNotEquals(first, led(GREY));
    }

    @Test void theChoiceDoesNotFlipBetweenTwoHives() {
        full(4, 5);
        loot(hive(0));
        // Back and forth on the known way between them, around the middle.
        var between = paths.trail().to(foot(PLACES.get(4)), foot(PLACES.get(5))).points();
        int middle = 0;
        while (between.get(middle).distanceTo(hive(4)) < between.get(middle).distanceTo(hive(5))) middle++;
        feet = between.get(middle);
        second();
        var target = led(GREEN);
        var nearest = new HashSet<Boolean>();
        for (int i = 0; i < 12; i++) {
            feet = between.get(middle - i % 2);
            nearest.add(feet.distanceTo(hive(4)) < feet.distanceTo(hive(5)));
            second();
            assertEquals(target, led(GREEN));
        }
        assertEquals(2, nearest.size(), "the nearest one took turns");
    }

    @Test void aHiveLeftBehindAndAnotherDirection() {
        full(4, 5, 6);
        loot(hive(0));
        second();
        var first = led(GREEN);
        walk(first);
        feet = foot(PLACES.get(1));
        second();
        second();
        assertNotEquals(first, led(GREEN), "it was visited in vain");
        // Off to the far side: the round begins there instead.
        full(3);
        feet = foot(PLACES.get(3));
        second();
        second();
        assertEquals(hive(3), beam().orElseThrow());
    }

    @Test void theQueenBeeKeepsThePlayerHere() {
        full(1, 2);
        loot(hive(4));
        feet = foot(PLACES.getFirst());
        loot(hive(0));
        game.accept(new Facts.Chat(GameText.of(HivePatterns.QUEEN.examples().getFirst()), false));
        second();
        assertEquals(hive(0), beam().orElseThrow());
        loot(hive(0));
        second();
        assertNotEquals(hive(0), led(GREEN));
    }

    @Test void waysOffIsTheOldPictureAndALateWayReachesAPlayerWhoStandsStill() {
        mapped.close();
        game.kernel().settings().set(Honeyhives.RANGE, 16L);
        full(1, 7);
        loot(hive(0));
        second();
        assertEquals(List.of(), way());
        assertTrue(beam().isEmpty(), "out of range");
        assertTrue(card().contains("Nearest"));
        var straight = List.of(hive(1), hive(7)).stream().mapToDouble(feet::distanceTo).min().orElseThrow();
        assertEquals(straight, values.get(Honeyhives.NEAREST).orElseThrow(), .06);
        mapped = paths.mapped(Id.of("test.paths"));
        second();
        led(GREEN);
        var way = way();
        second();
        assertEquals(way, way());
        learning.close();
        second();
        assertEquals(List.of(), way());
        assertTrue(beam().isEmpty());
        learning = paths.learn(Id.of("test.paths"));
        second();
        led(GREEN);
    }

    @Test void beamSwitchColourIslandAndWarp() {
        full(1, 2, 7);
        loot(hive(0));
        second();
        var target = led(GREEN);
        game.kernel().settings().set(Honeyhives.READY_COLOR, "123456");
        second();
        assertTrue(way().size() > 1);
        assertTrue(way().stream().allMatch(s -> ((s instanceof Shape.Line l ? l.argb() : ((Shape.Guide) s).argb()) & 0xFFFFFF) == 0x123456));
        game.kernel().settings().set(Honeyhives.READY_COLOR, "55FF55");
        game.kernel().settings().set(Honeyhives.BEAM, false);
        second();
        assertEquals(List.of(), way());
        assertTrue(beam().isEmpty());
        game.kernel().settings().set(Honeyhives.BEAM, true);
        second();
        assertEquals(target, led(GREEN));
        warp("hub");
        assertEquals(List.of(), marks());
        warp("foraging_3");
        assertEquals(target, led(GREEN));
        walk(target);
    }

    @Test void aLineAskedForGoesFirstAndTheRoundGoesOnAfterwards() {
        var asked = new AskedWays(game);
        warp("foraging_3");
        full(1, 2, 3, 4, 5, 6, 7);
        loot(hive(0));
        second();
        var target = led(GREEN);
        var way = way();
        var guide = new AskedLine(game);
        guide.set(false);
        assertEquals(target, led(GREEN));
        guide.set(true);
        assertEquals(List.of(), way(), "at once");
        assertTrue(beam().isPresent());
        assertTrue(card().contains("Next hive"));
        int before = asked.count;
        // At a hive and away again without a loot: no visit in vain.
        var from = feet;
        for (int stop : List.of(1, 2, 3)) {
            feet = foot(PLACES.get(stop));
            second();
            assertEquals(hive(stop), beam().orElseThrow(), "the nearest is marked");
        }
        feet = from;
        second();
        assertEquals(List.of(), way());
        assertEquals(before, asked.count, "no way that is not drawn");
        guide.set(false);
        assertEquals(target, led(GREEN), "the round goes on");
        assertEquals(way, way());

        // Emptied on the way elsewhere.
        guide.set(true);
        int other = target.equals(hive(5)) ? 6 : 5;
        feet = foot(PLACES.get(other));
        loot(hive(other));
        second();
        assertNotEquals(hive(other), beam().orElseThrow());
        guide.set(false);
        second();
        var seen = new HashSet<Vec3>(Set.of(hive(0), hive(other)));
        for (int i = 0; i < 6; i++) {
            var next = led(GREEN);
            assertTrue(seen.add(next), "each once");
            walk(next);
            loot(next);
            second();
        }
    }

    @Test void aLineSetBeforeTheLootAndAWarpWhileWaiting() {
        var guide = new AskedLine(game);
        guide.set(true);
        loot(hive(0));
        second();
        assertEquals(List.of(), way());
        assertTrue(PLACES.contains(beam().orElseThrow()));
        assertTrue(card().contains("Look at"));
        guide.set(false);
        second();
        led(GREY);
        guide.set(true);
        warp("foraging_3");
        assertEquals(List.of(), way());
        assertTrue(beam().isPresent());
        guide.close();
        second();
        led(GREY);
    }

    @Test void theSkipKeyLeadsOn() {
        full(4, 5);
        loot(hive(0));
        second();
        var first = led(GREEN);
        game.kernel().events().post(new FeatureKeyPressed(Id.of("foraging.honeyhive")));
        second();
        assertNotEquals(first, led(GREEN));
    }
}
