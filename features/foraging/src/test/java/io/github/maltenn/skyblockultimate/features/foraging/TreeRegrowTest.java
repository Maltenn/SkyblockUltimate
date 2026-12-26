package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Trees that are cut and grow back, block by block, on the ways that come with the mod. */
class TreeRegrowTest {
    private static final String APPLE = "11111111-1111-1111-1111-111111111111", PEAR = "22222222-2222-2222-2222-222222222222";
    private static final String FIG = "minecraft:stripped_spruce_wood", HELIX = "minecraft:stripped_birch_wood", AIR = "minecraft:air";
    /** Two small Fig Trees that stand 16 blocks or so apart. */
    private static final Vec3 ONE = new Vec3(-756, 115, -35), FAR = new Vec3(-641, 115, -43);

    /** The logs that stand. The view is open but for them, and closed while the player is behind a wall. */
    private final Set<Vec3> logs = new HashSet<>();
    private boolean wall, loaded = true;
    private int server;
    private ReplayHarness game;
    private Values values;
    private Vec3 feet = ONE.add(2.5, 0, .5);
    private long now = 1_000_000;

    @BeforeEach void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), new ModuleDescriptor(module.id(),
                module.dependsOn(), module.features().stream().filter(f -> f.id().equals(Id.of("foraging.tree_regrow"))).toList()));
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(feet); }
        });
        game.services().setBlockChanges(new BlockChanges() {
            @Override public boolean available() { return true; }
            @Override public Subscription watch(Set<String> ids) {
                assertTrue(ids.contains(FIG) && ids.contains("minecraft:mangrove_roots") && !ids.contains("minecraft:oak_log"));
                return () -> { };
            }
        });
        game.services().setVisibleBlocks(new VisibleBlocks() {
            @Override public boolean available() { return true; }
            @Override public boolean shown(Vec3 point) { return loaded; }
            @Override public Optional<PathHit> pathHit(List<Vec3> points) {
                Vec3 to = points.getLast(), cell = new Vec3(Math.floor(to.x()), Math.floor(to.y()), Math.floor(to.z()));
                if (wall) return Optional.of(new PathHit(0, points.getFirst(), points.getFirst()));
                return logs.contains(cell) ? Optional.of(new PathHit(0, to, cell)) : Optional.empty();
            }
        });
        values = game.kernel().services().get(Values.class);
        var paths = game.kernel().services().get(WalkedPaths.class);
        paths.learn(Id.of("test.paths"));
        paths.mapped(Id.of("test.paths"));
        warp("foraging_2", APPLE);
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void warp(String mode, String profile) {
        game.warp("mini" + ++server + "A", mode, "Apple", profile);
        logs.clear();
        for (var place : TreePlaces.GALATEA) logs.addAll(wood(place.at()));
        pass(2);
    }

    /** Twelve logs: a trunk of ten with two branches. */
    private static List<Vec3> wood(Vec3 place) {
        var all = new ArrayList<Vec3>();
        for (int y = 0; y < 10; y++) all.add(place.add(0, y, 0));
        all.add(place.add(1, 6, 0));
        all.add(place.add(0, 6, 1));
        return all;
    }

    private void read(SeenEntity... tags) {
        game.accept(new Facts.Entities("Me", feet.x(), feet.y(), feet.z(), List.of(tags)));
    }

    private static SeenEntity tag(Vec3 place, String text) {
        return new SeenEntity(77, SeenEntity.NAME_TAG, text, place.x() + .5, place.y() + 3, place.z() + .5, 0, 0);
    }

    private void pass(int seconds) {
        for (int i = 0; i < seconds * 5; i++) {
            now += 200;
            read();
            game.ticks(4);
        }
    }

    private void go(String block, List<Vec3> cells, boolean own) {
        for (var cell : cells) {
            if (own) game.kernel().events().post(new BlockMined(block, cell, now));
            logs.remove(cell);
            game.kernel().events().post(new BlockChanged(block, AIR, cell, now));
        }
    }

    private void back(String block, List<Vec3> cells) {
        for (var cell : cells) {
            logs.add(cell);
            game.kernel().events().post(new BlockChanged(AIR, block, cell, now));
        }
    }

    private void fell(String block, String name, Vec3 place, boolean own) {
        var wood = wood(place);
        go(block, wood.subList(0, 6), own);
        read(tag(place, name + " TREE 50%"));
        now += 500;
        go(block, wood.subList(6, 12), own);
        read(tag(place, name + " TREE 100%"));
    }

    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }

    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }
    private List<String> labels() {
        return shapes().stream().filter(Shape.Label.class::isInstance).map(s -> ((Shape.Label) s).text()).toList();
    }
    private boolean line() { return shapes().stream().anyMatch(Shape.Line.class::isInstance); }
    private Optional<Long> left() { return values.get(TreeRegrow.LEFT); }

    @Test void silentUntilATreeIsDownThenAboutThenExact() {
        assertEquals(List.of(), shapes());
        go(FIG, wood(ONE).subList(0, 5), true);
        pass(2);
        assertEquals(List.of(), shapes(), "a half cut tree says nothing");
        for (int round = 0; round < 3; round++) {
            fell(FIG, "FIG", ONE, true);
            pass(2);
            String word = round == 0 ? "Back within " : "~";
            assertTrue(labels().stream().anyMatch(l -> l.startsWith(word)), word + labels());
            assertTrue(labels().contains("Next tree"));
            assertTrue(line(), "a way to the next one");
            assertEquals(1L, values.get(TreeRegrow.GROWING).orElseThrow());
            pass(18);
            back(FIG, wood(ONE).subList(0, 6));
            pass(1);
            assertEquals(1L, values.get(TreeRegrow.GROWING).orElseThrow(), "half grown is not ready");
            pass(4);
            back(FIG, wood(ONE).subList(6, 12));
            pass(4);
            assertTrue(left().isEmpty(), "whole again");
        }
        fell(FIG, "FIG", ONE, true);
        pass(5);
        assertEquals(20, left().orElseThrow(), 2);
        assertTrue(labels().stream().anyMatch(l -> l.matches("\\d+s")), "exact now: " + labels());
    }

    @Test void theFirstTimeIsTheLongest() {
        fell(FIG, "FIG", ONE, true);
        pass(3);
        assertEquals(40, left().orElseThrow(), 2);
        assertTrue(labels().stream().anyMatch(l -> l.matches("Back within 4\\ds")), labels().toString());
    }

    private ForestTrees two() {
        var trees = new ForestTrees(TreePatterns.PROGRESS.compiled(), TreePatterns.PROTECTED.compiled());
        trees.add(new ForestTree("fig", ForestTree.Size.SMALL, ONE, true));
        trees.add(new ForestTree("fig", ForestTree.Size.SMALL, ONE.add(10, 0, 0), true));
        for (var log : wood(ONE)) trees.cut("fig", log, now, true);
        trees.read(List.of(new NameTag(5, "FIG TREE 100%", ONE.add(.5, 3, .5))), feet, now, tree -> true);
        assertTrue(trees.all().getFirst().fallen());
        now += 5000;
        return trees;
    }

    @Test void aNeighboursBranchLeavesTheCountdownAlone() {
        var trees = two();
        ForestTree down = trees.all().getFirst(), other = trees.all().getLast();
        long fell = down.fell;
        // Closer to the trunk that is gone than to its own.
        var branch = ONE.add(4, 6, 0);
        assertSame(other, trees.cut("fig", branch, now, false));
        assertEquals(fell, down.fell);
        assertFalse(down.standing);
        // It comes back to the tree that lost it, too.
        trees.grew("fig", branch, now + 100);
        assertTrue(down.back.isEmpty() && other.gone.isEmpty());
        // Nobody else can have had this one.
        trees.all().remove(other);
        assertNull(trees.cut("fig", branch, now, false));
        assertEquals(1, trees.all().size());
        assertEquals(fell, down.fell);
    }

    @Test void theLastLogsMoveTheFallOnlyForAMoment() {
        var trees = two();
        var down = trees.all().getFirst();
        trees.all().removeLast();
        long fell = down.fell;
        assertSame(down, trees.cut("fig", ONE.add(1, 1, 0), fell + 2000, true));
        assertNull(trees.cut("fig", ONE.add(2, 1, 0), fell + 4000, true), "each log would add three seconds");
        assertEquals(fell + 2000, down.fell);
    }

    @Test void aHalfGrownTreeCutAgainIsMissing() {
        for (boolean seen : new boolean[] {true, false}) {
            var trees = two();
            var down = trees.all().getFirst();
            var logs = wood(ONE).subList(0, 6);
            if (seen) for (var log : logs) trees.grew("fig", log, now);
            for (var log : logs) assertSame(down, trees.cut("fig", log, now + 500, true));
            assertFalse(down.fallen(), "nobody knows how long the rest takes");
            assertTrue(down.missing && !down.standing);
            for (var log : logs) trees.grew("fig", log, now + 1000);
            trees.settle(now + 10_000, grown -> true);
            assertTrue(down.missing && !down.standing, "until a log is seen at the trunk");
            for (var log : logs) trees.cut("fig", log, now + 11_000, true);
            trees.read(List.of(new NameTag(6, "FIG TREE 100%", ONE.add(.5, 3, .5))), feet, now + 11_000, tree -> true);
            assertTrue(down.fallen() && !down.missing, "down again, with a time again");
        }
    }

    private boolean marked(Vec3 place) {
        return shapes().stream().anyMatch(s -> s instanceof Shape.Outline outline && outline.box().min().distanceTo(place) < 1);
    }

    @Test void aTreeCutAgainIsReadyOnceItsTrunkIsSeen() {
        fell(FIG, "FIG", ONE, true);
        feet = ONE.add(8.5, 0, .5);
        pass(10);
        back(FIG, wood(ONE).subList(0, 6));
        pass(1);
        go(FIG, wood(ONE).subList(0, 6), true);
        pass(3);
        assertTrue(left().isEmpty());
        assertFalse(marked(ONE));
        back(FIG, wood(ONE));
        pass(5);
        assertTrue(marked(ONE));
    }

    @Test void anotherServerOfTheSameIslandStartsAnew() {
        fell(FIG, "FIG", ONE, true);
        pass(2);
        assertTrue(left().isPresent() && !shapes().isEmpty());
        game.accept(new Facts.Location("mini99Z", "SKYBLOCK", null, "foraging_2", null));
        assertTrue(left().isEmpty());
        pass(2);
        assertEquals(List.of(), shapes());
    }

    @Test void aHalfCutTreeHasNoTimer() {
        fell(FIG, "FIG", ONE, true);
        pass(2);
        var other = TreePlaces.GALATEA.stream().map(TreePlaces.Place::at).filter(at -> at.distanceTo(ONE) > 14)
                .min(Comparator.comparingDouble(ONE::distanceTo)).orElseThrow();
        go(FIG, wood(other).subList(0, 5), true);
        read(tag(other, "FIG TREE 40%"));
        now += 3000;
        read();
        read();
        pass(2);
        assertEquals(1L, values.get(TreeRegrow.GROWING).orElseThrow());
    }

    @Test void othersTreesCountOnlyInSightAndNeverBegin() {
        fell(FIG, "FIG", ONE, false);
        pass(3);
        assertEquals(List.of(), shapes(), "somebody else's tree");
        assertTrue(left().isEmpty());
        // The player joins in elsewhere: the one they saw go has its time.
        var second = TreePlaces.GALATEA.stream().filter(p -> p.kind().equals("fig") && p.at().distanceTo(ONE) > 14)
                .map(TreePlaces.Place::at).min(Comparator.comparingDouble(ONE::distanceTo)).orElseThrow();
        fell(FIG, "FIG", second, true);
        pass(2);
        assertEquals(2L, values.get(TreeRegrow.GROWING).orElseThrow());
    }

    @Test void aTreeThatFellBehindAWallIsNotTold() {
        wall = true;
        fell(FIG, "FIG", ONE, false);
        pass(3);
        wall = false;
        var second = TreePlaces.GALATEA.stream().filter(p -> p.kind().equals("fig") && p.at().distanceTo(ONE) > 14)
                .map(TreePlaces.Place::at).min(Comparator.comparingDouble(ONE::distanceTo)).orElseThrow();
        fell(FIG, "FIG", second, true);
        pass(2);
        assertEquals(1L, values.get(TreeRegrow.GROWING).orElseThrow());
    }

    @Test void aThrownAxeCountsThroughTheGift() {
        var wood = wood(ONE);
        go(FIG, wood, false);
        read(tag(ONE, "FIG TREE 85%"));
        chat("You helped cut 100% of the Fig Tree.");
        pass(2);
        assertTrue(left().isPresent(), "the tag may linger below 100");
    }

    @Test void endsSoonAfterTheLastTree() {
        fell(FIG, "FIG", ONE, true);
        pass(3);
        assertFalse(shapes().isEmpty());
        now += 3 * 60_000;
        pass(1);
        assertEquals(List.of(), shapes());
        assertTrue(left().isEmpty() && values.get(TreeRegrow.DISTANCE).isEmpty());
    }

    @Test void anotherServerStartsAnew() {
        for (int i = 0; i < 3; i++) {
            fell(FIG, "FIG", ONE, true);
            pass(25);
            back(FIG, wood(ONE));
            pass(4);
        }
        fell(FIG, "FIG", ONE, true);
        pass(2);
        assertTrue(left().isPresent());
        warp("foraging_2", APPLE);
        assertEquals(List.of(), shapes());
        assertTrue(left().isEmpty());
        fell(FIG, "FIG", ONE, true);
        pass(2);
        assertEquals(23, left().orElseThrow(), 2, "the learned time stays");
        warp("foraging_2", PEAR);
        fell(FIG, "FIG", ONE, true);
        pass(2);
        assertEquals(41, left().orElseThrow(), 2, "each profile learns its own");
    }

    @Test void warnsOnlyInsideTheTree() {
        fell(FIG, "FIG", ONE, true);
        feet = ONE.add(1.5, 0, .5);
        pass(35);
        assertEquals(List.of(), game.said(), "beside it");
        assertTrue(labels().stream().noneMatch(l -> l.startsWith("~")));
        back(FIG, wood(ONE));
        pass(4);
        fell(FIG, "FIG", ONE, true);
        feet = ONE.add(.5, 0, .5);
        pass(25);
        assertEquals(List.of(), game.said(), "the first log took 35 seconds");
        pass(15);
        assertEquals(List.of("foraging.tree_regrow line: The tree grows back where you stand"), game.said(), "once");
    }

    /** Thirty seconds is the longest: the first log can come much sooner. */
    @Test void warnsEarlyWhileNothingIsLearned() {
        fell(FIG, "FIG", ONE, true);
        feet = ONE.add(.5, 0, .5);
        pass(3);
        assertEquals(List.of(), game.said(), "time to step out");
        pass(4);
        assertEquals(List.of("foraging.tree_regrow line: The tree grows back where you stand"), game.said());
    }

    /** Slower than anybody said: the time is learned all the same, and nobody is led there meanwhile. */
    @Test void aSlowTreeIsLearnedToo() {
        fell(FIG, "FIG", ONE, true);
        pass(45);
        assertTrue(labels().contains("Soon"), labels().toString());
        pass(30);
        assertFalse(labels().contains("Soon"));
        back(FIG, wood(ONE));
        pass(4);
        fell(FIG, "FIG", ONE, true);
        pass(2);
        assertEquals(73, left().orElseThrow(), 2);
        assertTrue(labels().contains("~1m 13s") || labels().contains("~1m 14s"), labels().toString());
    }

    @Test void aProtectedTreeIsNeverNext() {
        var guarded = TreePlaces.GALATEA.stream().filter(TreePlaces.Place::guarded).toList();
        assertEquals(6, guarded.size());
        var trees = new ForestTrees(TreePatterns.PROGRESS.compiled(), TreePatterns.PROTECTED.compiled());
        var tree = new ForestTree("fig", ForestTree.Size.SMALL, ONE, true);
        trees.add(tree);
        var order = List.of(new NameTag(5, "Tree Protection Order", ONE.add(2, 1, 0)));
        tree.guarded = true;
        look(trees, List.of(), feet, true, 120);
        assertTrue(tree.guarded, "no order was ever read here, so seeing none says nothing");
        trees.read(order, feet, now, t -> true);
        assertTrue(tree.guarded);
        look(trees, List.of(), FAR, true, 60);
        assertTrue(tree.guarded, "too far to tell");
        look(trees, List.of(), feet, false, 60);
        assertTrue(tree.guarded, "something is in front of it");
        look(trees, List.of(), feet, true, 15);
        assertTrue(tree.guarded, "not yet");
        look(trees, order, feet, true, 1);
        look(trees, List.of(), feet, true, 15);
        assertTrue(tree.guarded, "it was only away for a moment");
        trees.cut("fig", ONE, now, false);
        assertTrue(tree.guarded, "somebody may have paid for that");
        look(trees, List.of(), feet, true, 6);
        assertFalse(tree.guarded);
    }

    /** Right beside a listed one, with no sign read, and with every other tree further away. */
    @Test void aListedProtectedTreeIsNotOfferedFromUpClose() {
        var guarded = TreePlaces.GALATEA.stream().filter(TreePlaces.Place::guarded).filter(p -> p.kind().equals("fig"))
                .map(TreePlaces.Place::at).toList();
        assertEquals(3, guarded.size());
        for (var at : guarded) {
            warp("foraging_2", APPLE);
            feet = at.add(8.5, 0, .5);
            var other = TreePlaces.GALATEA.stream().filter(p -> p.kind().equals("fig") && !p.guarded()).map(TreePlaces.Place::at)
                    .min(Comparator.comparingDouble(at::distanceTo)).orElseThrow();
            fell(FIG, "FIG", other, true);
            pass(30);
            assertTrue(labels().contains("Next tree"), labels().toString());
            for (var shape : shapes()) {
                if (shape instanceof Shape.Label l) assertTrue(l.position().distanceTo(at) > 4, l.toString());
                if (shape instanceof Shape.Outline o) assertTrue(o.box().min().distanceTo(at) > 2, o.toString());
            }
        }
    }

    @Test void aProtectedTreeSomebodyCutHasNoCountdown() {
        var at = TreePlaces.GALATEA.stream().filter(TreePlaces.Place::guarded).filter(p -> p.kind().equals("fig"))
                .map(TreePlaces.Place::at).findFirst().orElseThrow();
        fell(FIG, "FIG", at, true);
        pass(2);
        assertTrue(left().isEmpty(), "nobody should wait for one that costs a fine");
        assertTrue(shapes().stream().noneMatch(s -> s instanceof Shape.Label l && l.position().distanceTo(at) < 4));
    }

    @Test void aProtectedTreeStaysSoWhenItIsKnownElsewhere() {
        var tree = new ForestTree("helix", ForestTree.Size.ANY, ONE, false);
        tree.guarded = true;
        assertTrue(tree.elsewhere().guarded);
    }

    @Test void groundThatIsNotThereYetTellsNothing() {
        fell(FIG, "FIG", ONE, false);
        loaded = false;
        pass(3);
        loaded = true;
        var second = TreePlaces.GALATEA.stream().filter(p -> p.kind().equals("fig") && !p.guarded() && p.at().distanceTo(ONE) > 14)
                .map(TreePlaces.Place::at).min(Comparator.comparingDouble(ONE::distanceTo)).orElseThrow();
        fell(FIG, "FIG", second, true);
        pass(2);
        assertEquals(1L, values.get(TreeRegrow.GROWING).orElseThrow(), "whether the first one fell in sight is not known");
    }

    private void look(ForestTrees trees, List<NameTag> tags, Vec3 from, boolean clear, int seconds) {
        for (int i = 0; i < seconds * 5; i++) trees.read(tags, from, now += 200, t -> clear);
    }

    @Test void anOrderOnATextDisplayCountsAsWell() {
        fell(FIG, "FIG", ONE, true);
        pass(2);
        var next = next();
        read(new SeenEntity(78, SeenEntity.TEXT, "Tree Protection\nOrder", next.x(), next.y(), next.z(), 0, 0));
        pass(2);
        assertNotEquals(next, next());
    }

    private Vec3 next() {
        return shapes().stream().filter(s -> s instanceof Shape.Label label && label.text().equals("Next tree"))
                .map(s -> ((Shape.Label) s).position()).findFirst().orElseThrow();
    }

    @Test void helixHasNoTimeUntilOneWasSeen() {
        warp("foraging_3", APPLE);
        Vec3 at = new Vec3(-621, 122, 270);
        feet = at.add(3.5, 0, .5);
        logs.addAll(wood(at));
        fell(HELIX, "HELIX", at, true);
        pass(3);
        assertEquals(List.of(), shapes());
        pass(27);
        back(HELIX, wood(at));
        pass(4);
        fell(HELIX, "HELIX", at, true);
        pass(3);
        assertEquals(27, left().orElseThrow(), 2);
        assertTrue(labels().getFirst().startsWith("~"));
    }
}
