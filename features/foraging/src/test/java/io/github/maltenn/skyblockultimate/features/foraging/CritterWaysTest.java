package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.command.FeatureKeyPressed;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.testkit.AskedLine;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The round over critter places, on the ways of Galatea and Torrhus Canyon that come with the mod. */
class CritterWaysTest {
    private static final String APPLE = "11111111-1111-1111-1111-111111111111";
    private static final List<Vec3> LEAVES = HuntPlaces.of("hideonleaf"), SUNS = HuntPlaces.of("hideonsun");

    private ReplayHarness game;
    private Values values;
    private WalkedPaths paths;
    private Subscription learning, mapped;
    private Vec3 feet = foot(LEAVES.getFirst());
    private long now;

    @BeforeEach void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), new ModuleDescriptor(module.id(),
                module.dependsOn(), module.features().stream().filter(f -> f.id().equals(Id.of("foraging.critters"))).toList()));
        // Everything the marks can say. What the player gets by default is in the platform's MarksTest.
        game.kernel().settings().set(Critters.MARK, "name");
        game.kernel().settings().set(Critters.SPOT_MARK, "both");
        game.services().setVisibleBlocks(new VisibleBlocks() {
            @Override public boolean available() { return true; }
        });
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(feet); }
            @Override public Optional<Look> look() { return Optional.of(new Look(0, 0)); }
        });
        values = game.kernel().services().get(Values.class);
        paths = game.kernel().services().get(WalkedPaths.class);
        learning = paths.learn(Id.of("test.paths"));
        mapped = paths.mapped(Id.of("test.paths"));
        game.kernel().settings().set(Critters.SPOT_BEAM, true);
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private static Vec3 foot(Vec3 place) { return place.add(.5, 0, .5); }

    private void warp(String mode) {
        game.warp("mini1A", mode, "Apple", APPLE);
        second();
    }

    private void read(SeenEntity... entities) {
        game.accept(new Facts.Entities("Me", feet.x(), feet.y(), feet.z(), List.of(entities)));
    }

    private void second() {
        now += 1000;
        read();
        game.ticks(20);
    }

    /** Finds of a kind that has no listed places, saved earlier. */
    private void found(String mode, String kind, Collection<Vec3> places) {
        warp("hub");
        game.kernel().settings().set(Critters.SPOTS_DATA, places.stream().map(p -> island(mode) + "|" + kind + "|"
                + (int) p.x() + "," + (int) p.y() + "," + (int) p.z() + "|1|5").collect(Collectors.joining("\n")));
        warp(mode);
    }

    private static String island(String mode) { return mode.equals("foraging_2") ? "galatea" : "torrhus_canyon"; }

    private List<Shape> marks() { return game.services().worldShapes().shapes(); }

    private List<Shape> way() {
        return marks().stream().filter(s -> s instanceof Shape.Line || s instanceof Shape.Guide).toList();
    }

    /** The marked places, the first one first. */
    private List<Vec3> marked() {
        return marks().stream().filter(s -> s instanceof Shape.Outline).map(s -> ((Shape.Outline) s).box().min()).toList();
    }

    /** Mark, beam, line and value agree. */
    private Vec3 led() {
        var first = marked().getFirst();
        assertEquals(first, marks().stream().filter(Shape.Beam.class::isInstance)
                .map(s -> ((Shape.Beam) s).base().add(-.5, -.5, -.5)).findFirst().orElseThrow());
        assertEquals(first.distanceTo(feet), values.get(Critters.NEXT).orElseThrow(), .06);
        var way = way();
        assertTrue(way.size() > 1, "a line");
        assertTrue(way.stream().noneMatch(s -> s instanceof Shape.Line l && l.throughWalls()));
        assertTrue(game.services().worldShapes().tagged().stream()
                .anyMatch(group -> "route".equals(group.category()) && group.shapes().equals(way)));
        if (way.size() < 48) assertEquals(foot(first), ((Shape.Line) way.getLast()).to(), "it leads to the mark");
        return first;
    }

    /** On foot along the line until the place is checked off. The choice must hold until then. */
    private void walk(Vec3 target) {
        for (int step = 0; step < 900; step++) {
            var way = way();
            var first = ((Shape.Guide) way.getFirst()).to().add(0, -.6, 0);
            feet = feet.distanceTo(first) > 1 ? first
                    : ((Shape.Line) way.get(1)).to().add(0, way.size() == 2 ? 0 : -.6, 0);
            second();
            if (marked().isEmpty() || !marked().getFirst().equals(target)) {
                assertTrue(feet.distanceTo(target) <= 9, "it holds: " + feet + " " + target);
                return;
            }
        }
        fail("never there");
    }

    private double onFoot(Vec3 from, Vec3 to) {
        var way = paths.trail().to(foot(from), foot(to));
        if (way.isEmpty() || way.points().getLast().distanceTo(foot(to)) > 4) return Double.POSITIVE_INFINITY;
        double sum = 0;
        for (int i = 1; i < way.points().size(); i++) sum += way.points().get(i).distanceTo(way.points().get(i - 1));
        return sum;
    }

    /** Nearer in the air is a place that is at least 40 blocks further on foot. */
    private void acrossACliff(String mode, String kind, List<Vec3> places) {
        warp(mode);
        Vec3 from = null, air = null, foot = null;
        double most = 40;
        for (var a : places) {
            var near = places.stream().filter(p -> p != a && p.distanceTo(a) > 12 && p.distanceTo(a) < 120)
                    .sorted(Comparator.comparingDouble(a::distanceTo)).limit(4).toList();
            for (int i = 0; i < near.size(); i++) for (int j = i + 1; j < near.size(); j++) {
                double more = onFoot(a, near.get(i)) - onFoot(a, near.get(j));
                if (!(more > most) || more == Double.POSITIVE_INFINITY) continue;
                most = more;
                from = a;
                air = near.get(i);
                foot = near.get(j);
            }
        }
        assertNotNull(from, "such a place");
        feet = foot(from);
        found(mode, kind, List.of(air, foot));
        assertEquals(foot, led());
        assertTrue(air.distanceTo(feet) < foot.distanceTo(feet));
        walk(foot);
        assertEquals(air, led());
    }

    @Test void onFootOnGalatea() { acrossACliff("foraging_2", "birries", LEAVES); }

    @Test void onFootInTorrhusCanyon() { acrossACliff("foraging_3", "blue_jay", SUNS); }

    @Test void theRoundMovesOnAndACheckedPlaceComesBack() {
        game.kernel().settings().set(Critters.RECHECK_SECONDS, 1800L);
        game.kernel().settings().set(Critters.SPOT_RANGE, 500L);
        var some = LEAVES.subList(0, 6);
        found("foraging_2", "birries", some);
        // The player stands at the first one, which is checked at once.
        var seen = new HashSet<>(Set.of(some.getFirst()));
        long begun = now;
        while (!marked().isEmpty()) {
            var next = led();
            assertTrue(seen.add(next), "not one that was checked");
            walk(next);
        }
        assertEquals(Set.copyOf(some), seen);
        assertEquals(List.of(), marks());
        assertTrue(values.get(Critters.NEXT).isEmpty());
        now = begun + 1_800_000 - 2000;
        second();
        assertEquals(List.of(), marks());
        now += 2000;
        second();
        assertEquals(some.getFirst(), led(), "the first one is open again");
    }

    @Test void aPlaceThatOpensAgainJoinsARunningRound() {
        game.kernel().settings().set(Critters.SPOT_MARKERS, 10L);
        found("foraging_2", "birries", LEAVES.subList(0, 4));
        assertEquals(3, marked().size());
        var target = led();
        feet = feet.add(0, 0, 9);
        now += 120_000;
        second();
        assertEquals(4, marked().size());
        assertEquals(4, Set.copyOf(marked()).size());
        assertTrue(marked().contains(target));
    }

    @Test void aCritterInTheMiddleDoesNotRestartTheRound() {
        found("foraging_2", "birries", LEAVES.subList(0, 8));
        var target = led();
        read(new SeenEntity(1, SeenEntity.BODY, "minecraft:tadpole", feet.x() + 9, feet.y(), feet.z(), .5, .3));
        game.ticks(20);
        assertEquals(List.of(), way());
        assertTrue(values.get(Critters.NEXT).isEmpty());
        assertEquals(2, marks().size(), "only the critter");
        second();
        assertEquals(target, led());
        assertEquals(9L, values.get(Critters.KNOWN).orElseThrow(), "it was learned");
    }

    @Test void theChoiceDoesNotFlipBetweenTwoPlaces() {
        warp("foraging_3");
        // Back and forth around the middle of the way between them.
        List<Vec3> between = List.of();
        Vec3 a = null, b = null;
        for (int i = 1; i < SUNS.size() && between.size() < 20; i++) {
            a = SUNS.getFirst();
            b = SUNS.get(i);
            between = paths.trail().to(foot(a), foot(b)).points();
        }
        assertTrue(between.size() >= 20);
        int middle = 0;
        while (between.get(middle).distanceTo(a) < between.get(middle).distanceTo(b)) middle++;
        feet = between.get(middle);
        found("foraging_3", "blue_jay", List.of(a, b));
        var target = led();
        var nearest = new HashSet<Boolean>();
        for (int i = 0; i < 30; i++) {
            feet = between.get(middle - i % 2);
            nearest.add(feet.distanceTo(a) < feet.distanceTo(b));
            second();
            assertEquals(target, led());
        }
        assertEquals(2, nearest.size(), "the nearest one took turns");
    }

    @Test void manyOwnFindsGiveOneBoundedRound() {
        game.kernel().settings().set(Critters.SPOT_RANGE, 500L);
        game.kernel().settings().set(Critters.SPOT_MARKERS, 10L);
        var many = new LinkedHashSet<Vec3>();
        for (int i = 0; many.size() < 200; i++) many.add(LEAVES.get(i % LEAVES.size()).add(i / LEAVES.size() * 5, 0, 0));
        found("foraging_2", "birries", many);
        assertEquals(200L, values.get(Critters.KNOWN).orElseThrow());
        for (int i = 0; i < 5; i++) {
            var next = led();
            assertEquals(10, Set.copyOf(marked()).size());
            var others = many.stream().sorted(Comparator.comparingDouble(p -> p.distanceTo(feet))).toList();
            assertTrue(others.indexOf(next) < 100, "one nearby");
            walk(next);
        }
    }

    @Test void withoutKnownWaysTheNearestIsMarkedAndALateWayReachesAPlayerWhoStandsStill() {
        mapped.close();
        game.kernel().settings().set(Critters.SPOT_MARKERS, 3L);
        found("foraging_2", "birries", LEAVES);
        var nearest = LEAVES.stream().skip(1).filter(p -> p.distanceTo(feet) > 5)
                .sorted(Comparator.comparingDouble(p -> p.distanceTo(feet))).limit(3).toList();
        assertEquals(nearest, marked());
        assertEquals(List.of(), way());
        assertEquals(nearest.getFirst().distanceTo(feet), values.get(Critters.NEXT).orElseThrow(), .06);
        mapped = paths.mapped(Id.of("test.paths"));
        second();
        led();
        var way = way();
        second();
        assertEquals(way, way());
        learning.close();
        second();
        assertEquals(List.of(), way());
        assertEquals(nearest, marked());
    }

    @Test void theSamePlaceIsMarkedWithoutTheBeam() {
        found("foraging_2", "birries", LEAVES.subList(0, 12));
        var target = led();
        game.kernel().settings().set(Critters.SPOT_BEAM, false);
        second();
        assertEquals(2, marks().size(), "a box and its name");
        assertEquals(List.of(target), marked());
        game.kernel().settings().set(Critters.SPOT_BEAM, true);
        assertEquals(target, led());
        game.kernel().settings().set(Critters.COLOR, "birries=123456");
        assertEquals(target, led());
        assertTrue(way().stream().allMatch(s -> ((s instanceof Shape.Line l ? l.argb() : ((Shape.Guide) s).argb()) & 0xFFFFFF) == 0x123456));
        game.kernel().settings().set(Critters.SPOT_MARKERS, 0L);
        second();
        assertEquals(List.of(), marks());
        assertTrue(values.get(Critters.NEXT).isEmpty());
    }

    @Test void aWarpBeginsAgainAndKeepsTheHunt() {
        warp("foraging_2");
        read(new SeenEntity(30, SeenEntity.BODY, "minecraft:shulker", feet.x() + 2, feet.y(), feet.z(), 1, 1, "green", 1L));
        second();
        String saved = game.kernel().settings().get(Critters.SPOTS_DATA);
        assertEquals(1, saved.lines().count());
        walk(led());
        led();
        warp("hub");
        assertEquals(List.of(), marks());
        warp("foraging_2");
        led();
        assertEquals(saved, game.kernel().settings().get(Critters.SPOTS_DATA), "nothing new is saved");
    }

    @Test void theEndOfTheWayIsAsNearAsItGets() {
        // Over a listed place, further up than a check reaches, but close enough for a way to end there.
        warp("foraging_2");
        found("foraging_2", "birries", List.of(LEAVES.get(1).add(0, 6, 0), LEAVES.get(4)));
        for (int i = 0; i < 2; i++) walk(led());
        assertEquals(List.of(), marks());
    }

    /** The marks without the line. */
    private Vec3 waits() {
        assertEquals(List.of(), way());
        var first = marked().getFirst();
        assertEquals(1, marks().stream().filter(Shape.Beam.class::isInstance).count());
        assertEquals(first.distanceTo(feet), values.get(Critters.NEXT).orElseThrow(), .06);
        assertTrue(values.get(CritterCard.KEY).isPresent());
        return first;
    }

    @Test void aLineAskedForGoesFirstAndTheRoundGoesOnAfterwards() {
        game.kernel().settings().set(Critters.SPOT_RANGE, 500L);
        var asked = new AskedWays(game);
        var some = LEAVES.subList(0, 8);
        found("foraging_2", "birries", some);
        var target = led();
        var way = way();
        var guide = new AskedLine(game);
        guide.set(false);
        assertEquals(target, led());
        guide.set(true);
        var nearest = some.stream().skip(1).min(Comparator.comparingDouble(p -> p.distanceTo(feet))).orElseThrow();
        assertEquals(nearest, waits(), "at once, and one you pass is marked");
        int before = asked.count;
        for (int i = 0; i < 20; i++) second();
        waits();
        assertEquals(before, asked.count, "no way that is not drawn");
        guide.set(false);
        assertEquals(target, led(), "the round goes on");
        assertEquals(way, way());

        // One checked on the way elsewhere, and out of range for a while.
        guide.set(true);
        var passed = some.stream().filter(p -> !p.equals(target) && !p.equals(some.getFirst())).findFirst().orElseThrow();
        var from = feet;
        feet = foot(passed);
        second();
        assertNotEquals(passed, waits());
        feet = new Vec3(5000, 70, 5000);
        second();
        assertEquals(List.of(), marks());
        feet = from;
        second();
        waits();
        guide.set(false);
        var seen = new HashSet<Vec3>(Set.of(passed, some.getFirst()));
        for (int i = 0; i < 3; i++) {
            var next = led();
            assertTrue(seen.add(next), "not one that was checked");
            walk(next);
        }

        guide.set(true);
        warp("foraging_2");
        waits();
        guide.close();
        led();
    }

    @Test void standingWhereAWayEndsChecksNothingWhileWaiting() {
        warp("foraging_2");
        var place = LEAVES.get(1).add(0, 6, 0);
        found("foraging_2", "birries", List.of(place));
        led();
        var guide = new AskedLine(game);
        guide.set(true);
        feet = foot(LEAVES.get(1));
        for (int i = 0; i < 5; i++) second();
        assertEquals(place, waits());
        guide.set(false);
        second();
        assertEquals(List.of(), marks(), "as near as it gets, now that the guide leads");
    }

    @Test void theSkipKeyLeadsOn() {
        found("foraging_2", "birries", LEAVES.subList(1, 4));
        var first = led();
        game.kernel().events().post(new FeatureKeyPressed(Id.of("foraging.critters")));
        second();
        assertNotEquals(first, led());
    }
}
