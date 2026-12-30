package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import io.github.maltenn.skyblockultimate.api.ui.Element;

class CrittersTest {
    private static final SeenEntity FISH = new SeenEntity(1, SeenEntity.BODY, "minecraft:tadpole", 10, 64, 0, .5, .3);
    private static final SeenEntity LEAF = new SeenEntity(2, SeenEntity.BODY, "minecraft:shulker", 14, 64, 0, 1, 1, "green", 1L);
    private static final Setting<Boolean> ENABLED = Setting.toggle("foraging.critters.enabled", true);
    @TempDir Path folder;
    private ReplayHarness game;
    private Values values;
    private long now;
    private Vec3 feet = new Vec3(0, 64, 0);

    /** Nothing in the way, or a wall. */
    private boolean wall;
    private final VisibleBlocks world = new VisibleBlocks() {
        @Override public boolean available() { return true; }
        @Override public Optional<PathHit> pathHit(List<Vec3> points) {
            return wall ? Optional.of(new PathHit(0, points.getFirst(), points.getFirst())) : Optional.empty();
        }
    };

    @BeforeEach void start() { open(null); }

    private void open(String saved) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(), m.dependsOn(),
                m.features().stream().filter(f -> f.id().equals(Id.of("foraging.critters"))).toList()));
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), modules.toArray(ModuleDescriptor[]::new));
        // Everything the marks can say. What the player gets by default is in the platform's MarksTest.
        game.kernel().settings().set(Critters.MARK, "name");
        game.kernel().settings().set(Critters.SPOT_MARK, "both");
        game.kernel().settings().set(Critters.ALERT, true);
        game.kernel().settings().set(Critters.SPOT_MARKERS, 3L);
        game.kernel().settings().set(Critters.SPOT_BEAM, true);
        if (saved != null) game.kernel().settings().loadJson(saved);
        game.services().setVisibleBlocks(world);
        game.services().setPlayerPosition(new PlayerPosition() {
            @Override public boolean available() { return true; }
            @Override public Optional<Vec3> feet() { return Optional.of(feet); }
            @Override public Optional<Look> look() { return Optional.of(new Look(0, 0)); }
        });
        values = game.kernel().services().get(Values.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("foraging_2");
    }

    private void location(String mode) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, mode, null));
    }

    private void read(SeenEntity... entities) {
        game.accept(new Facts.Entities("Me", feet.x(), feet.y(), feet.z(), List.of(entities)));
    }

    private List<Shape> marks() { return game.services().worldShapes().shapes(); }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private SeenEntity frog(int id, double x) {
        return new SeenEntity(id, SeenEntity.BODY, "minecraft:frog", x, 64, 0, .5, .5);
    }

    private SeenEntity tag(int id, double x) {
        return new SeenEntity(id, SeenEntity.NAME_TAG, "Lotum", x, 69, 0, 0, 0);
    }

    private void frogs(double x) {
        read(frog(10, x), tag(11, x), frog(20, 5), tag(21, 5));
    }

    private void hit(int id, double x) {
        game.kernel().events().post(new EntityAttacked(id, new Vec3(x, 64, 0), now));
    }

    /** The shard tracker is not even here: the catch counts by its chat line. */
    @Test void aCatchCountsWithoutTheShardTracker() {
        game.accept(new Facts.Chat(GameText.of("LASSO! You caught x2 Hideonleaf Shards!"), false));
        assertEquals(2L, values.get(Critters.TOTAL).orElseThrow());
    }

    private void shard() {
        game.services().triggers().fire(Id.of("foraging.shard_gained"), Map.of("name", "Lotum Shard", "count", 1));
    }

    private void line(double x) {
        var lines = marks().stream().filter(Shape.Line.class::isInstance).map(Shape.Line.class::cast).toList();
        assertEquals(1, lines.size());
        assertEquals(new Vec3(x, 64.25, 0), lines.getFirst().to());
        assertEquals(feet.add(0, 1.5, 0), lines.getFirst().from());
        assertFalse(lines.getFirst().throughWalls());
        assertEquals(Math.round(x * 10) / 10.0, values.get(Critters.TARGET_DISTANCE).orElseThrow());
        assertEquals(1, marks().stream().filter(s -> s instanceof Shape.Outline o && o.filled()
                && !o.throughWalls() && o.box().center().x() == x && (o.argb() >>> 24) < 128).count());
    }

    private void noLine() {
        assertTrue(marks().stream().noneMatch(Shape.Line.class::isInstance));
        assertTrue(values.get(Critters.TARGET_DISTANCE).isEmpty());
    }

    @Test void mobReaderStripsHealthAndBareTagsNeverGetABox() {
        location("lotus_atoll");
        // Guessed tag from the wiki level and health. Skysoft only checks the word.
        var label = new SeenEntity(11, SeenEntity.NAME_TAG, "[Lv1] Lotum 4/4\u2764", 10, 65, 0, 0, 0);
        read(label);
        assertTrue(marks().isEmpty());
        read(new SeenEntity(10, SeenEntity.MOB, null, 10, 64, 0, .5, .5), label,
                frog(10, 10), frog(20, 10.5));
        assertEquals(1L, values.get(Critters.NEARBY).orElseThrow());
        hit(10, 10);
        line(10);
        location("foraging_2");
        noLine();
        assertFalse(game.kernel().events().hasSubscribers(EntityAttacked.class));
    }

    @Test void lotumMarksAreQuietAndScoped() {
        var alerts = new ArrayList<Object>();
        values.observe(Id.of("sbu.alert.line"), line -> line.ifPresent(alerts::add));
        var seen = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("foraging.critter_seen"), seen::add);
        assertFalse(game.session().mobs().watchedBodies().contains("minecraft:frog"));
        assertFalse(game.kernel().events().hasSubscribers(EntityAttacked.class));
        location("lotus_atoll");
        assertEquals(Set.of("minecraft:frog"), game.session().mobs().watchedBodies());
        assertTrue(game.kernel().events().hasSubscribers(EntityAttacked.class));
        read(frog(10, 9), tag(11, 9), frog(20, 5), tag(21, 30));
        assertEquals(2, marks().size());
        assertTrue(marks().getFirst() instanceof Shape.Outline o && !o.throughWalls() && !o.filled());
        assertTrue(marks().getLast() instanceof Shape.Label l && !l.throughWalls() && l.showDistance()
                && l.text().isEmpty(), "its own tag already says Lotum");
        assertEquals("lotum", seen.getFirst().get("kind"));
        assertEquals(1L, values.get(Critters.NEARBY).orElseThrow());
        assertEquals("Lotum", values.get(Critters.NEAREST).orElseThrow());
        assertTrue(alerts.isEmpty());
        assertTrue(game.alerts().isEmpty());
        game.kernel().settings().set(Critters.COLOR, "lotum=123456");
        game.kernel().settings().set(Critters.MARK, "outline");
        assertEquals(1, marks().size());
        assertEquals(0xFF123456, ((Shape.Outline) marks().getFirst()).argb());
        game.kernel().settings().set(Critters.RANGE, 8L);
        assertTrue(marks().isEmpty());
        assertEquals(0L, values.get(Critters.KNOWN).orElseThrow());
        game.kernel().settings().set(Critters.LOTUM, false);
        assertTrue(game.session().mobs().watchedBodies().isEmpty());
        assertFalse(game.kernel().events().hasSubscribers(EntityAttacked.class));
        frogs(6);
        assertTrue(marks().isEmpty());
    }

    @Test void followsLastHitThroughHopsUntilCatch() {
        var caught = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("foraging.critter_caught"), caught::add);
        location("lotus_atoll");
        frogs(10);
        noLine();
        hit(10, 5);
        line(10);
        frogs(13.26);
        line(13.26);
        assertEquals(5.0, values.get(Critters.DISTANCE).orElseThrow());
        assertTrue(values.get(CritterCard.KEY).orElseThrow().rows().getFirst().text().startsWith("13 m"));
        hit(21, 6.5);
        line(5);
        shard();
        noLine();
        assertEquals(List.of(Map.of("kind", "lotum", "count", 1L, "session", 1L)), caught);
        assertTrue(values.get(CritterCard.KEY).orElseThrow().hint().contains("1 Lotum"));
    }

    @Test void missingReadHidesImmediatelyAndExpiresAtThreeSeconds() {
        var lost = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("foraging.lotum_lost"), lost::add);
        location("lotus_atoll");
        frogs(10);
        hit(10, 10);
        read();
        noLine();
        now = 2999;
        frogs(11);
        line(11);
        now = 4000;
        read();
        now = 6999;
        read();
        assertTrue(lost.isEmpty());
        now++;
        read();
        frogs(11);
        noLine();
        assertEquals(List.of(Map.of("seconds", 7L)), lost);
        hit(10, 11);
        read();
        shard();
        now += 3000;
        read();
        assertEquals(1, lost.size());
    }

    @Test void timeoutCountsFromLatestHitAndLineModesReleaseListener() {
        location("lotus_atoll");
        frogs(10);
        hit(10, 10);
        now = 1000;
        hit(10, 10);
        now = 30_999;
        frogs(12);
        line(12);
        now++;
        frogs(12);
        noLine();
        game.kernel().settings().set(Critters.LOTUM_LINE, "nearest");
        assertFalse(game.kernel().events().hasSubscribers(EntityAttacked.class));
        line(5);
        frogs(2);
        line(2);
        game.kernel().settings().set(Critters.LOTUM_LINE, "off");
        hit(10, 2);
        noLine();
        assertEquals(4, marks().size());
        assertFalse(game.kernel().events().hasSubscribers(EntityAttacked.class));
    }

    @Test void warpKeepsCatchAndForgetsFrog() {
        String profile = "00000000-0000-0000-0000-000000000001";
        game.warp("mini2", "lotus_atoll", "Apple", profile);
        var alerts = new ArrayList<Object>();
        values.observe(Id.of("sbu.alert.line"), line -> line.ifPresent(alerts::add));
        var lost = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("foraging.lotum_lost"), lost::add);
        shard();
        frogs(10);
        hit(10, 10);
        line(10);
        game.warp("mini3", "lotus_atoll", "Apple", profile);
        frogs(10);
        noLine();
        read();
        now += 4000;
        read();
        assertTrue(lost.isEmpty());
        assertTrue(alerts.isEmpty());
        assertTrue(game.alerts().isEmpty());
        assertEquals(1L, values.get(Critters.TOTAL).orElseThrow());
        assertEquals(1L, values.get(Critters.SESSION).orElseThrow());
    }

    private static final SeenEntity TURTLE = new SeenEntity(7, SeenEntity.BODY, "minecraft:turtle", 7, 64, 0, 1, .5);
    private static final SeenEntity AXOLOTL = new SeenEntity(8, SeenEntity.BODY, "minecraft:axolotl", 8, 64, 0, .5, .3);
    private static final SeenEntity JAY = new SeenEntity(9, SeenEntity.BODY, "minecraft:parrot", 9, 64, 0, .5, .9, "blue", 1L);

    @Test void localSpeciesShareMarksCardAndSpotsAndCanBeSwitchedOff() {
        read(FISH, LEAF, TURTLE, AXOLOTL, JAY);
        assertEquals(4L, values.get(Critters.NEARBY).orElseThrow());
        assertEquals(4L, values.get(Critters.KNOWN).orElseThrow());
        assertEquals("Shellwise", values.get(Critters.NEAREST).orElseThrow());
        assertTrue(CritterCard.render(values).toString().contains("Coralot"));
        game.kernel().settings().set(Critters.SHELLWISE, false);
        assertEquals("Coralot", values.get(Critters.NEAREST).orElseThrow());
        game.kernel().settings().set(Critters.CORALOT, false);
        assertEquals(2L, values.get(Critters.NEARBY).orElseThrow());
        location("foraging_3");
        game.kernel().settings().set(Critters.COLOR, "blue_jay=123456");
        read(TURTLE, AXOLOTL, JAY);
        assertEquals("Blue Jay", values.get(Critters.NEAREST).orElseThrow());
        assertEquals(1L, values.get(Critters.KNOWN).orElseThrow());
        assertTrue(marks().stream().anyMatch(s -> s instanceof Shape.Outline o && o.argb() == 0xFF123456));
        game.kernel().settings().set(Critters.BLUE_JAY, false);
        assertTrue(marks().isEmpty());
        assertFalse(game.session().mobs().watchedBodies().contains("minecraft:parrot"));
    }

    @Test void aPlaceCountsOnceItsCritterWasInSight() {
        wall = true;
        read(TURTLE);
        assertEquals(1L, values.get(Critters.NEARBY).orElseThrow());
        assertEquals(0L, values.get(Critters.KNOWN).orElseThrow(), "it loaded behind a wall");
        wall = false;
        read(TURTLE);
        assertEquals(1L, values.get(Critters.KNOWN).orElseThrow());
        read(TURTLE);
        assertEquals(1L, values.get(Critters.KNOWN).orElseThrow());
    }

    @Test void aNameCannotTurnAnotherVariantIntoABlueJay() {
        location("foraging_3");
        var mob = new SeenEntity(9, SeenEntity.MOB, null, 9, 64, 0, .5, .9);
        var tag = new SeenEntity(12, SeenEntity.NAME_TAG, "Blue Jay", 9, 65, 0, 0, 0);
        for (String color : List.of("", "red_blue", "yellow_blue", "gray", "green")) {
            read(mob, tag, new SeenEntity(9, SeenEntity.BODY, "minecraft:parrot", 9, 64, 0, .5, .9, color, 1L));
            assertTrue(marks().isEmpty());
        }
        read(mob, tag, JAY);
        assertEquals(1L, values.get(Critters.NEARBY).orElseThrow());
        read();
        assertFalse(CritterCard.render(values).toString().contains("0 near"));
        game.services().triggers().fire(Id.of("foraging.shard_gained"), Map.of("name", "Blue Jay", "count", 2));
        assertTrue(CritterCard.render(values).toString().contains("2 Blue Jay"));
    }

    @Test void conflictingTagsRidersAndLeashesWin() {
        var mob = new SeenEntity(7, SeenEntity.MOB, null, 7, 64, 0, 1, .5);
        var tag = new SeenEntity(12, SeenEntity.NAME_TAG, "[Lv90] Zombie 2,000/2,000\u2764", 7, 65, 0, 0, 0);
        read(TURTLE, mob, tag);
        assertTrue(marks().isEmpty());
        read(TURTLE, tag);
        assertTrue(marks().isEmpty());
        read(TURTLE, AXOLOTL, new SeenEntity(7, SeenEntity.RIDE, "minecraft:turtle", 7, 64, 0, 1, .5, "rider:20", 1L),
                new SeenEntity(8, SeenEntity.LEASH, "own", 8, 64, 0, .5, .3));
        assertTrue(marks().isEmpty());
        assertEquals(0L, values.get(Critters.KNOWN).orElseThrow());
        read(TURTLE, mob, new SeenEntity(12, SeenEntity.NAME_TAG, "Shellwise", 7, 65, 0, 0, 0));
        assertEquals(1L, values.get(Critters.NEARBY).orElseThrow());
    }

    @Test void arrivalAndWarpBackAreQuiet() {
        var alerts = new ArrayList<Object>();
        values.observe(Id.of("sbu.alert.line"), line -> line.ifPresent(alerts::add));
        read(AXOLOTL);
        assertTrue(alerts.isEmpty());
        read(AXOLOTL, TURTLE);
        assertEquals(1, alerts.size());
        now += 12_000;
        game.warp("mini1", "foraging_2", "Apple", "691d6a3b-23ea-4541-80b5-771facc73b1");
        read();
        read(TURTLE);
        assertEquals("Shellwise", values.get(Critters.NEAREST).orElseThrow());
        assertEquals(1, alerts.size());
    }

    @Test void liveShapesAlertsAndSwitches() {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("foraging.critter_seen"), events::add);
        var alerts = new ArrayList<Object>();
        values.observe(Id.of("sbu.alert.line"), line -> line.ifPresent(alerts::add));
        assertEquals(Element.EMPTY, CritterCard.render(values));
        read();
        read(FISH, LEAF, new SeenEntity(3, SeenEntity.BODY, "minecraft:shulker", 5, 64, 0, 1, 1, "purple", 1L));
        assertEquals(4, marks().size());
        assertEquals(2, marks().stream().filter(s -> s instanceof Shape.Outline o && !o.throughWalls() && !o.filled()).count());
        assertEquals(2, marks().stream().filter(s -> s instanceof Shape.Label l && !l.throughWalls()).count());
        assertEquals(2L, values.get(Critters.NEARBY).orElseThrow());
        assertEquals("Birries", values.get(Critters.NEAREST).orElseThrow());
        assertEquals(10.0, values.get(Critters.DISTANCE).orElseThrow());
        assertTrue(CritterCard.render(values).toString().contains("10 m ←"));
        read(FISH, LEAF);
        assertEquals(2, events.size());
        game.readLines();
        assertEquals(List.of("Birries · 10 m", "Hideonleaf · 14 m"), alerts);
        game.kernel().settings().set(Critters.HIDEONLEAF, false);
        assertEquals(2, marks().size());
        assertEquals(Set.of("minecraft:tadpole", "minecraft:turtle", "minecraft:axolotl"), game.session().mobs().watchedBodies());
        game.kernel().settings().set(Critters.COLOR, "broken,birries=123456");
        assertTrue(marks().stream().anyMatch(s -> s instanceof Shape.Outline o && o.argb() == 0xFF123456));
        game.kernel().settings().set(ENABLED, false);
        game.kernel().features().refresh();
        assertTrue(marks().isEmpty());
        assertTrue(values.get(Critters.NEARBY).isEmpty());
        assertTrue(values.get(CritterCard.KEY).isEmpty());
        assertTrue(game.session().mobs().watchedBodies().isEmpty());
    }

    @Test void repeatedNameRespectsSettingsAndIsland() {
        var body = new SeenEntity(4, SeenEntity.MOB, null, 9, 64, 0, 1, 1);
        var tag = new SeenEntity(5, SeenEntity.NAME_TAG, "[Lv5] Hideonleaf 20/20❤", 9, 65, 0, 1, 1);
        read(body, tag);
        assertEquals(1L, values.get(Critters.NEARBY).orElseThrow());
        game.kernel().settings().set(Critters.HIDEONLEAF, false);
        read(body, tag);
        assertEquals(0L, values.get(Critters.NEARBY).orElseThrow());
        game.kernel().settings().set(Critters.HIDEONLEAF, true);
        read(body, tag);
        assertEquals(1L, values.get(Critters.NEARBY).orElseThrow());
        location("foraging_3");
        read(body, tag);
        assertEquals(0L, values.get(Critters.NEARBY).orElseThrow());
    }

    @Test void namedMobAndIslandChanges() {
        read(new SeenEntity(4, SeenEntity.MOB, null, 9, 64, 0, 1, 1),
                new SeenEntity(5, SeenEntity.NAME_TAG, "[Lv5] Hideonleaf 20/20❤", 9, 65, 0, 1, 1));
        assertEquals("Hideonleaf", values.get(Critters.NEAREST).orElseThrow());
        location("foraging_3");
        assertTrue(marks().isEmpty());
        assertEquals(Set.of("minecraft:shulker", "minecraft:parrot"), game.session().mobs().watchedBodies());
        read(new SeenEntity(6, SeenEntity.BODY, "minecraft:shulker", 8, 64, 0, 1, 1, "yellow", 1L));
        assertEquals("Hideonsun", values.get(Critters.NEAREST).orElseThrow());
        location("hub");
        read(FISH);
        assertTrue(marks().isEmpty());
        assertTrue(values.get(Critters.NEARBY).isEmpty());
        assertFalse(game.session().mobs().wanted());
    }

    private SeenEntity shulker(Vec3 at, String color) {
        return new SeenEntity(30, SeenEntity.BODY, "minecraft:shulker", at.x(), at.y(), at.z(), 1, 1, color, 1L);
    }

    private List<Shape> way() {
        return marks().stream().filter(s -> s instanceof Shape.Line || s instanceof Shape.Guide).toList();
    }

    @Test void firstVisitIsQuietUntilTheFirstCritterThenLeadsToListedPlaces() {
        String profile = "00000000-0000-0000-0000-000000000001";
        for (var stop : List.of(List.of("foraging_2", "hideonleaf", "green"), List.of("foraging_3", "hideonsun", "yellow"))) {
            var places = HuntPlaces.of(stop.get(1));
            feet = places.getFirst();
            game.warp("mini2", stop.get(0), "Apple", profile);
            read();
            game.ticks(20);
            assertEquals(List.of(), marks(), "a visit for something else");
            assertTrue(values.get(CritterCard.KEY).isEmpty());
            read(shulker(feet.add(2, 0, 0), stop.get(2)));
            read();
            assertEquals(1L, values.get(Critters.KNOWN).orElseThrow());
            assertEquals(3, marks().stream().filter(Shape.Beam.class::isInstance).count());
            double next = values.get(Critters.NEXT).orElseThrow();
            assertTrue(next > 5, "not the one just seen: " + next);
            game.warp("mini3", stop.get(0), "Apple", profile);
            read();
            assertEquals(3, marks().stream().filter(Shape.Beam.class::isInstance).count(), "a warp keeps the hunt");
        }
        assertEquals(2, game.kernel().settings().get(Critters.SPOTS_DATA).lines().count(), "own finds only");
    }

    @Test void aLineToTheNextPlaceUnderTheBeamSwitch() {
        var paths = game.kernel().services().get(WalkedPaths.class);
        paths.learn(Id.of("test.paths"));
        paths.mapped(Id.of("test.paths"));
        game.warp("mini2", "foraging_2", "Apple", "00000000-0000-0000-0000-000000000001");
        feet = HuntPlaces.of("hideonleaf").getFirst().add(.5, 0, .5);
        read(shulker(feet.add(2, 0, 0), "green"));
        assertEquals(List.of(), way());
        read();
        game.ticks(10);
        assertTrue(way().size() > 1);
        assertTrue(way().getFirst() instanceof Shape.Guide g && !g.throughWalls());
        // Along the line to its end: it is held, and the place is checked off there.
        var target = marks().stream().filter(Shape.Beam.class::isInstance).findFirst().orElseThrow();
        for (int step = 0; step < 400 && marks().contains(target); step++) {
            var line = way();
            var first = ((Shape.Guide) line.getFirst()).to().add(0, -.6, 0);
            feet = feet.distanceTo(first) > 1 ? first
                    : ((Shape.Line) line.get(1)).to().add(0, line.size() == 2 ? 0 : -.6, 0);
            read();
            game.ticks(10);
            if (marks().contains(target)) assertEquals(target, marks().stream().filter(Shape.Beam.class::isInstance).findFirst().orElseThrow());
        }
        assertFalse(marks().contains(target), "it arrives");
        assertTrue(way().size() > 1, "and goes on");
        game.kernel().settings().set(Critters.SPOT_BEAM, false);
        game.ticks(10);
        assertEquals(List.of(), way());
        assertTrue(values.get(Critters.NEXT).isPresent());
    }

    @Test void emptyPlacesAndSavedSettings() {
        read(FISH);
        read();
        assertTrue(marks().stream().anyMatch(Shape.Beam.class::isInstance));
        assertEquals(1L, values.get(Critters.KNOWN).orElseThrow());
        feet = new Vec3(5, 64, 0);
        read();
        assertTrue(marks().isEmpty());
        feet = new Vec3(0, 64, 0);
        now = 119_999;
        read();
        assertTrue(values.get(Critters.NEXT).isEmpty());
        now++;
        read();
        assertEquals(10.0, values.get(Critters.NEXT).orElseThrow());
        now++;
        read(LEAF);
        location("hub");
        healthy();
        open(game.kernel().settings().toJson());
        read();
        assertEquals(2L, values.get(Critters.KNOWN).orElseThrow());
        assertEquals(2, marks().stream().filter(Shape.Beam.class::isInstance).count());
    }

    @Test void catchesCheckPlacesAndExpireCard() {
        var caught = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("foraging.critter_caught"), caught::add);
        read(LEAF);
        feet = new Vec3(7, 64, 0);
        read();
        game.services().triggers().fire(Id.of("foraging.shard_gained"), Map.of("name", "Hideonleaf", "count", 1));
        assertEquals(1L, values.get(Critters.SESSION).orElseThrow());
        assertEquals(1L, values.get(Critters.TOTAL).orElseThrow());
        assertEquals(List.of(Map.of("kind", "hideonleaf", "count", 1L, "session", 1L)), caught);
        assertTrue(marks().isEmpty());
        assertTrue(CritterCard.render(values).toString().contains("Caught 1"));
        now = 10_000;
        read();
        assertEquals(Element.EMPTY, CritterCard.render(values));
    }

    @Test void aRightClickFollowsAFrogToo() {
        assertFalse(game.kernel().events().hasSubscribers(EntityUsed.class));
        location("lotus_atoll");
        frogs(10);
        noLine();
        game.kernel().events().post(new EntityUsed(10, new Vec3(5, 64, 0), List.of(), now));
        line(10);
        game.kernel().settings().set(Critters.LOTUM_LINE, "off");
        assertFalse(game.kernel().events().hasSubscribers(EntityUsed.class));
    }
}
