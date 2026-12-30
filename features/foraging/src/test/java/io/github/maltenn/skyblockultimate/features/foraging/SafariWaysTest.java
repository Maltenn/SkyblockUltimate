package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.command.FeatureKeyPressed;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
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

/** The Hideyho search and the tour over Floor Drop places, on the ways of the Safari that come with the mod. */
class SafariWaysTest {
    private static final String APPLE = "11111111-1111-1111-1111-111111111111";
    private static final String HIDE = "[MOB] Hideyho: No peeking!", FOUND = "[MOB] Hideyho: Aah! You found me!";
    private static final String DROP = "FLOOR DROP! You found Mossybit Shard on the ground!";
    private static final int BLUE = 0x75CFFF, AMBER = 0xFFB454;
    private static final Set<String> FEATURES = Set.of("foraging.safari", "foraging.floor_drops", "foraging.capsule", "foraging.shards");
    private static final Vec3 SPAWN = new Vec3(-49.5, 68, 22.5);

    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private WalkedPaths paths;
    private Subscription learning, mapped;
    private Vec3 feet = SPAWN;
    private long now;
    /** Whether something stands between the player and every point. */
    private boolean walled;
    private Vec3 lying;

    @BeforeEach void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), new ModuleDescriptor(module.id(),
                module.dependsOn(), module.features().stream().filter(f -> FEATURES.contains(f.id().value())).toList()));
        // Everything the marks can say. What the player gets by default is in the platform's MarksTest.
        game.kernel().settings().set(SafariHelper.THING_MARK, "name");
        game.kernel().settings().set(SafariHelper.SPOT_MARK, "both");
        game.kernel().settings().set(FloorDrops.MARK, "name");
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(feet); }
            @Override public Optional<Look> look() { return Optional.empty(); }
        });
        game.services().setParticles(new Particles() {
            @Override public boolean available() { return true; }
            @Override public Subscription watch(Set<String> types) { return () -> {}; }
        });
        game.services().setVisibleBlocks(new VisibleBlocks() {
            @Override public boolean available() { return true; }
            @Override public Optional<PathHit> pathHit(List<Vec3> points) {
                return walled ? Optional.of(new PathHit(0, points.getFirst(), new Vec3(0, -60, 0))) : Optional.empty();
            }
        });
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().settings();
        paths = game.kernel().services().get(WalkedPaths.class);
        learning = paths.learn(Id.of("test.paths"));
        mapped = paths.mapped(Id.of("test.paths"));
        warp("mini1A", "safari");
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void warp(String server, String mode) {
        game.warp(server, mode, "Apple", APPLE);
        second();
    }

    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }

    private void read(SeenEntity... more) {
        var all = new ArrayList<>(List.of(more));
        for (int i = 0; lying != null && i < 3; i++) {
            all.add(new SeenEntity(900 + i, SeenEntity.ITEM_DISPLAY, "minecraft:string", lying.x() + .2 + .2 * i, lying.y() + .2, lying.z() + .5, 0, 0));
        }
        game.accept(new Facts.Entities("Me", feet.x(), feet.y(), feet.z(), all));
    }

    private void second() {
        now += 1000;
        read();
        game.ticks(20);
    }

    /** A real drop in this block, sparkling. */
    private void drop(Vec3 block) {
        lying = block;
        game.kernel().events().post(new ParticleSeen("minecraft:happy_villager", block.add(.5, 1.2, .5), now));
        second();
    }

    private List<Shape> marks() { return game.services().worldShapes().shapes(); }

    private static int argb(Shape shape) {
        return (shape instanceof Shape.Line line ? line.argb() : ((Shape.Guide) shape).argb()) & 0xFFFFFF;
    }

    private List<Shape> way() {
        var way = marks().stream().filter(s -> s instanceof Shape.Line || s instanceof Shape.Guide).toList();
        assertTrue(way.stream().map(SafariWaysTest::argb).distinct().count() <= 1, "two guides at once");
        assertTrue(way.stream().noneMatch(s -> s instanceof Shape.Line l && l.throughWalls()));
        assertTrue(way.isEmpty() || game.services().worldShapes().tagged().stream()
                .anyMatch(group -> "route".equals(group.category()) && group.shapes().equals(way)));
        return way;
    }

    private boolean leads(int colour) { return !way().isEmpty() && argb(way().getFirst()) == colour; }

    private Vec3 beam() {
        return marks().stream().filter(Shape.Beam.class::isInstance).map(s -> ((Shape.Beam) s).base()).findFirst().orElseThrow();
    }

    /** Beam, label, first box and line name one place. */
    private Vec3 hideyho() {
        assertTrue(leads(BLUE), "a line");
        Vec3 next = beam();
        assertEquals(List.of(next.add(0, 1, 0)), labels("Next Hideyho spot"));
        if (way().size() < 48) assertTrue(((Shape.Line) way().getLast()).to().distanceTo(next) < 1.5);
        return next;
    }

    private List<Vec3> labels(String text) {
        return marks().stream().filter(s -> s instanceof Shape.Label l && l.text().equals(text)).map(s -> ((Shape.Label) s).position()).toList();
    }

    /** The place of the tour, at foot height. */
    private Vec3 place() {
        assertTrue(leads(AMBER), "a line");
        var signs = labels("Look for drops");
        assertEquals(1, signs.size());
        return signs.getFirst().add(0, -2, 0);
    }

    private void nothingForDrops() {
        assertFalse(leads(AMBER));
        assertEquals(List.of(), labels("Look for drops"));
    }

    private void step() {
        var way = way();
        var first = ((Shape.Guide) way.getFirst()).to().add(0, -.6, 0);
        feet = feet.distanceTo(first) > 1 || way.size() == 1 ? first
                : ((Shape.Line) way.get(1)).to().add(0, way.size() == 2 ? 0 : -.6, 0);
        second();
    }

    private double onFoot(Vec3 from, Vec3 to) {
        var way = paths.trail().to(from, to);
        if (way.isEmpty() || way.points().getLast().distanceTo(to) > 4) return Double.POSITIVE_INFINITY;
        double sum = 0;
        for (int i = 1; i < way.points().size(); i++) sum += way.points().get(i).distanceTo(way.points().get(i - 1));
        return sum;
    }

    @Test void theSafariHasWaysToEveryListedPlace() {
        assertTrue(paths.here());
        for (var what : List.of("hideyho", "floor_drops")) for (var place : HuntPlaces.of(what)) {
            assertTrue(onFoot(SPAWN, place.add(.5, 0, .5)) < 1000, what + " " + place);
        }
    }

    @Test void aHideyhoPlaceNearerOnFootBeatsOneNearerInTheAir() {
        var places = HuntPlaces.of("hideyho").stream().map(p -> p.add(.5, 0, .5)).toList();
        int differs = 0;
        for (var from : places) {
            feet = from.add(0, 0, 0);
            var others = places.stream().filter(p -> p.distanceTo(from) > 6).toList();
            var air = Collections.min(others, Comparator.comparingDouble(from::distanceTo));
            second();
            chat(HIDE);
            second();
            var next = hideyho();
            if (onFoot(from, next) + 10 < onFoot(from, air)) differs++;
            chat(FOUND);
            // Finds are not wanted here: they would change the list.
            settings.set(SafariHelper.SPOTS_DATA, "");
            warp("mini" + differs + from.x(), "safari");
        }
        assertTrue(differs > 0, "somewhere the nearest in the air is the longer walk");
    }

    @Test void theSearchIsWalkedToItsEndAndClearsItsLine() {
        chat(HIDE);
        second();
        var seen = new HashSet<Vec3>();
        for (int turns = 0; values.get(SafariHelper.HIDEYHO_PLACES_LEFT).orElseThrow() > 0; turns++) {
            assertTrue(turns < 25);
            var next = hideyho();
            assertTrue(seen.add(next), "not one that was checked");
            for (int i = 0; i < 400 && !way().isEmpty() && hideyho().equals(next); i++) {
                step();
                // The search has a time limit, and this walk is not about it.
                now -= 1000;
            }
            assertTrue(feet.distanceTo(next) <= 9, "it holds until there: " + feet + " " + next);
        }
        assertEquals(List.of(), way());
        chat(FOUND);
        chat(HIDE);
        second();
        hideyho();
        chat(FOUND);
        assertEquals(List.of(), marks());
    }

    @Test void seeingHimOrLeavingClearsTheLine() {
        chat(HIDE);
        second();
        var next = hideyho();
        read(new SeenEntity(1, SeenEntity.NAME_TAG, "\uE087 Hideyho", feet.x() + 9, feet.y() + 1, feet.z(), .5, 2));
        assertEquals(List.of(), way());
        now += 4000;
        second();
        assertEquals(next, hideyho());
        warp("mini2B", "safari");
        assertEquals(List.of(), marks());
        chat(HIDE);
        second();
        hideyho();
        warp("mini3C", "hub");
        assertEquals(List.of(), marks());
    }

    @Test void walkedPathsOffIsTheOldPicture() {
        mapped.close();
        learning.close();
        chat(HIDE);
        second();
        assertEquals(List.of(), way());
        var spots = new SafariSpots();
        assertEquals(new SafariSearch(0, spots, null).visit(feet, List.of()).getFirst(), beam());
        assertEquals(5, marks().stream().filter(Shape.Outline.class::isInstance).count());
        chat(FOUND);
        chat(DROP);
        second();
        assertEquals(List.of(), marks());
        // Ways that come late reach a player who stands still.
        learning = paths.learn(Id.of("test.paths"));
        mapped = paths.mapped(Id.of("test.paths"));
        second();
        place();
        chat(HIDE);
        second();
        hideyho();
    }

    @Test void aLineSetByHandHidesOurs() {
        chat(HIDE);
        second();
        var next = hideyho();
        var guide = new AskedLine(game);
        guide.set(true);
        second();
        assertEquals(List.of(), way());
        assertEquals(next, beam(), "the marks stay");
        guide.set(false);
        second();
        hideyho();
        chat(FOUND);
        chat(DROP);
        place();
        // A soul hunt and the tour are equals: whichever leads goes on.
        var soul = game.kernel().services().get(GuideLines.class).join(Id.of("test.souls"), GuideLines.Rank.STARTED, () -> {});
        assertFalse(soul.lead(true));
        second();
        place();
        chat(HIDE);
        second();
        hideyho();
        guide.set(true);
        second();
        assertEquals(List.of(), way());
        guide.set(false);
        second();
        hideyho();
        assertFalse(soul.lead(true));
        chat(FOUND);
        assertTrue(soul.lead(true), "the search ended, and the hunt came first");
        second();
        nothingForDrops();
        soul.close();
        place();
    }

    @Test void onlyAPickupStartsTheTour() {
        var beside = HuntPlaces.of("floor_drops").getFirst();
        feet = beside.add(3.5, 0, .5);
        drop(beside);
        assertEquals(1, marks().stream().filter(Shape.Outline.class::isInstance).count(), "the drop itself");
        lying = null;
        second();
        now += 60_000;
        second();
        assertEquals(List.of(), marks(), "one that was only seen");
        chat(DROP);
        var next = place();
        assertNotEquals(beside.add(.5, 0, .5), next);
        assertTrue(marks().stream().noneMatch(s -> s instanceof Shape.Outline || s instanceof Shape.Beam), "no box where no drop is");
        now += FloorDropTour.INTEREST_MS;
        second();
        assertEquals(List.of(), marks(), "nothing found for a while");
        chat(DROP);
        place();
        settings.set(FloorDrops.PLACES, false);
        assertEquals(List.of(), marks());
        settings.set(FloorDrops.PLACES, true);
        place();
        settings.set(FloorDrops.MARK, "outline");
        assertTrue(leads(AMBER));
        assertEquals(List.of(), labels("Look for drops"));
    }

    @Test void theTourStartsAndStopsByCommand() {
        var commands = game.services().modCommands();
        feet = HuntPlaces.of("floor_drops").getFirst().add(.5, 0, .5);
        second();
        assertTrue(labels("Look for drops").isEmpty());
        assertTrue(commands.run("drops").text().contains("places to look at"));
        assertFalse(labels("Look for drops").isEmpty());
        commands.run("drops stop");
        assertTrue(labels("Look for drops").isEmpty());
        warp("mini2B", "foraging_2");
        assertEquals("Only on the Critter Safari", commands.run("drops").text());
    }

    @Test void theTourVisitsAPlaceOncePerVisit() {
        chat(DROP);
        second();
        var seen = new LinkedHashSet<Vec3>();
        for (int turn = 0; turn < 20; turn++) {
            var next = place();
            assertTrue(seen.add(next), "not again: " + next);
            for (int i = 0; i < 200 && !labels("Look for drops").isEmpty() && place().equals(next); i++) step();
            assertTrue(feet.distanceTo(next) <= FloorDropTour.CLOSE, feet + " " + next);
            chat(DROP);
            second();
        }
        var first = seen.getFirst();
        feet = SPAWN;
        warp("mini2B", "safari");
        assertEquals(List.of(), marks(), "a new visit, nobody asked yet");
        chat(DROP);
        assertEquals(first, place(), "and every place is open again");
    }

    @Test void aPlaceBehindAWallIsNotCheckedInPassing() {
        var tour = new FloorDropTour(paths);
        var place = HuntPlaces.of("floor_drops").getFirst().add(.5, 0, .5);
        assertFalse(tour.wanted(now));
        tour.pickedUp(null, now);
        assertTrue(tour.wanted(now));
        assertEquals(113, tour.left());
        tour.check(place.add(0, 0, 5), at -> false);
        assertEquals(113, tour.left());
        tour.check(place.add(0, 0, 1), at -> false);
        assertEquals(112, tour.left(), "standing at it");
        var other = HuntPlaces.of("floor_drops").getLast().add(.5, 0, .5);
        tour.check(other.add(0, 0, 5), at -> true);
        assertTrue(tour.left() < 112);
        assertFalse(tour.wanted(now + FloorDropTour.INTEREST_MS));
    }

    @Test void aRealDropInSightComesFirst() {
        chat(DROP);
        second();
        var next = place();
        var block = new Vec3(Math.floor(feet.x()) + 9, feet.y(), Math.floor(feet.z()));
        walled = true;
        drop(block);
        assertEquals(next, place(), "behind a wall it changes nothing");
        walled = false;
        second();
        nothingForDrops();
        assertEquals(1, labels("Floor Drop").size());
        walled = true;
        second();
        nothingForDrops();
        press("foraging.floor_drops");
        lying = null;
        second();
        assertEquals(next, place(), "the key skips only what is shown");
    }

    @Test void theTourGivesWayToTheSearchAndToACapsule() {
        chat(DROP);
        second();
        var next = place();
        chat(HIDE);
        second();
        hideyho();
        nothingForDrops();
        chat(FOUND);
        second();
        assertEquals(next, place());
        chat(CapsulePatterns.THROWN.examples().getFirst());
        second();
        assertEquals("catching", values.get(CapsuleHelper.STATE).orElseThrow());
        nothingForDrops();
        now += 1_000_000;
        chat(DROP);
        second();
        place();
    }

    @Test void onlyOnTheSafari() {
        feet = HuntPlaces.of("hideonleaf").getFirst().add(.5, 0, .5);
        for (String mode : List.of("foraging_2", "foraging_3")) {
            warp("mini9Z", mode);
            chat(DROP);
            second();
            assertEquals(List.of(), marks(), mode);
        }
    }

    @Test void theSkipKeyLeadsOn() {
        chat(HIDE);
        second();
        var next = hideyho();
        press("foraging.critters");
        second();
        assertEquals(next, hideyho());
        press("foraging.safari");
        second();
        assertNotEquals(next, hideyho());
        chat(FOUND);
        press("foraging.safari");
        chat(DROP);
        second();
        var place = place();
        press("foraging.floor_drops");
        second();
        assertNotEquals(place, place());
    }

    private void press(String feature) { game.kernel().events().post(new FeatureKeyPressed(Id.of(feature))); }
}
