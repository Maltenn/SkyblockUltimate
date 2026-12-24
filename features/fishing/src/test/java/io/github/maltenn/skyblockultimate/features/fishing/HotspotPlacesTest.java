package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Ground;
import io.github.maltenn.skyblockultimate.api.world.WalkedPaths.Route;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.testkit.AskedLine;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The Hotspot Radar on the places and ways that come with the mod. */
class HotspotPlacesTest {
    private static final int ACCENT = 0xFF6FD8FF;
    /** Two of the listed places in the Hub, and a live tag recorded at the second one. */
    private static final Vec3 START = new Vec3(54.5, 68, -21.5), POND = new Vec3(43.5, 69, -59.5), TAG = new Vec3(40.5, 68.492, -52.5);
    private final Tracks tracks = new Tracks();
    private ReplayHarness game;
    private Values values;
    private ValuePublisher<SkyblockItem> hand;
    private WalkedPaths paths;
    private Subscription learning;
    private Vec3 feet = START;
    private long now = 100_000;

    private static final class Tracks implements Particles {
        public boolean available() { return true; }
        public boolean sentAvailable() { return true; }
        public Subscription watch(Set<String> types) { return () -> {}; }
        public Subscription watchSent(Set<String> types) { return () -> {}; }
    }

    @BeforeEach
    void start(@TempDir Path dir) {
        game = ReplayHarness.withServices(dir, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.services().setParticles(tracks);
        paths = game.kernel().services().get(WalkedPaths.class);
        learning = paths.learn(Id.of("test.paths"));
        paths.mapped(Id.of("test.paths"));
        values = game.session().values();
        hand = values.publish(SkyblockValues.HELD_ITEM);
        warp("hub");
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private static SkyblockItem item(String id) {
        return new SkyblockItem(id, Optional.empty(), id, List.of(), 1, Optional.empty(),
                id.endsWith("_ROD") ? "FISHING ROD" : "", false, Optional.empty(), 0, 0, false,
                Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    private void warp(String mode) {
        now += 6000;
        game.warp("mini" + now, mode, "Apple", "00000000-0000-0000-0000-000000000001");
        hand.set(item("FISHING_ROD"));
        read();
    }

    private void read(Vec3... tags) {
        var seen = new ArrayList<SeenEntity>();
        for (Vec3 p : tags) seen.add(new SeenEntity((int) p.x(), SeenEntity.NAME_TAG, "HOTSPOT", p.x(), p.y(), p.z(), 0, 0));
        game.accept(new Facts.Entities("Me", feet.x(), feet.y(), feet.z(), seen));
    }

    private void radar(Vec3 target) {
        Vec3 eye = feet.add(0, 1.62, 0), shift = eye.add(-HotspotTrailTest.ORIGIN.x(), -HotspotTrailTest.ORIGIN.y(), -HotspotTrailTest.ORIGIN.z());
        game.kernel().events().post(new ItemUsed(item("HOTSPOT_RADAR"), eye, new Vec3(1, 0, 0), now));
        Vec3 aim = target.add(-shift.x(), -shift.y(), -shift.z());
        for (int i = 0; i < 15; i++) {
            now += 40;
            Vec3 p = HotspotTrailTest.sample(aim, 0, 0, i).add(shift.x(), shift.y(), shift.z());
            game.kernel().events().post(new ParticleSent("minecraft:flame", p, new Vec3(0, 0, 0), 1, 0, false, now));
        }
        now += 400;
        game.ticks(2);
    }

    private String source() { return values.get(Hotspots.SOURCE).orElse("none"); }

    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }

    private Optional<Vec3> beam() {
        return shapes().stream().filter(Shape.Beam.class::isInstance).map(s -> ((Shape.Beam) s).base()).findFirst();
    }

    private List<Shape> way() {
        return game.services().worldShapes().tagged().stream().filter(g -> "route".equals(g.category()))
                .flatMap(g -> g.shapes().stream()).toList();
    }

    private static Vec3 end(Shape shape) {
        return shape instanceof Shape.Guide g ? g.to() : ((Shape.Line) shape).to();
    }

    private String saved() {
        return game.services().trackers().tracker(Id.of("fishing.hotspots")).label("spots.hub").orElse("");
    }

    /** The beam is where the radar points, as without any listed place. */
    private Vec3 guessed(Vec3 aim) {
        assertEquals("guess", source());
        Vec3 beam = beam().orElseThrow();
        assertTrue(beam.distanceTo(aim) < 3, "the radar's own estimate, not a listed place: " + beam);
        assertTrue(shapes().stream().anyMatch(s -> s instanceof Shape.Label l && l.text().equals("Hotspot (guess)")));
        assertEquals(Math.round(feet.distanceTo(beam)), values.get(Hotspots.GUESS_DISTANCE).orElseThrow());
        var card = values.get(Hotspots.CARD).orElseThrow();
        assertEquals("guess", card.radar());
        assertEquals(0, card.learned());
        assertEquals("", saved());
        return beam;
    }

    /** Where known ground ends, before the faint last stretch. */
    private Vec3 ground() {
        return ((Shape.Line) way().getLast()).from().add(0, -.6, 0);
    }

    @Test
    void onAFirstVisitTheLineLeadsToTheShoreAndPointsAtTheGuess() {
        assertEquals(List.of(), shapes(), "nothing before the radar");
        radar(TAG);
        Vec3 beam = guessed(TAG);
        var way = way();
        assertTrue(way.size() > 3);
        assertInstanceOf(Shape.Guide.class, way.getFirst());
        assertTrue(ground().distanceTo(POND) < 1, "to where one can stand: " + ground());
        assertEquals(beam, end(way.getLast()));
        assertEquals(Route.faint(ACCENT), ((Shape.Line) way.getLast()).argb());
        for (Shape s : way) {
            assertFalse(s instanceof Shape.Line l ? l.throughWalls() : ((Shape.Guide) s).throughWalls());
            int argb = s instanceof Shape.Line l ? l.argb() : ((Shape.Guide) s).argb();
            assertTrue(argb == ACCENT || argb == Route.faint(ACCENT));
        }
        game.ticks(40);
        read();
        assertEquals(way, way(), "the same while standing still");
        now += 1000;
        radar(TAG.add(0, 0, -5));
        assertNotEquals(beam, beam().orElseThrow());
        assertTrue(ground().distanceTo(POND) < 1);
        assertEquals(beam().orElseThrow(), end(way().getLast()), "the same shore, another guess");
        feet = beam().orElseThrow().add(9, 0, 0);
        read();
        assertEquals("none", source());
        assertEquals(List.of(), shapes(), "arrived, and no hotspot is there");
    }

    @Test
    void ownSpotWinsAndALiveTagWinsOverBoth() {
        read(TAG);
        read();
        now += 1100;
        read();
        String own = saved();
        assertTrue(own.startsWith("v1;"));
        radar(POND);
        assertEquals("seen", source());
        assertTrue(beam().orElseThrow().distanceTo(TAG) < 1);
        assertEquals(1, values.get(Hotspots.CARD).orElseThrow().learned());
        assertFalse(way().isEmpty(), "known ground ends on the shore, 8 blocks before it");
        assertEquals(beam().orElseThrow(), end(way().getLast()));
        assertEquals(own, saved(), "the bundled place is not in the save");
        game.kernel().settings().set(Hotspots.LEARN, false);
        assertEquals("none", source());
        now += 1000;
        radar(POND);
        assertEquals("guess", source(), "learning off leaves out the player's own");
        assertTrue(ground().distanceTo(POND) < 1, "the line still knows the shore");
        read(TAG);
        assertEquals("none", source());
        now += 1000;
        radar(POND);
        assertEquals("live", source());
        assertEquals(own, saved());
    }

    @Test
    void withoutAPlaceCloseByTheLineGoesToTheGuess() {
        Vec3 aim = new Vec3(20, 70, -30);
        assertNull(FishingPlaces.nearest(FishingPlaces.of(FishingPlaces.HOTSPOT, "hub"), aim, 18));
        radar(aim);
        Vec3 beam = guessed(aim);
        if (!way().isEmpty()) assertEquals(beam, end(way().getLast()));
        warp("mining_1");
        radar(feet.add(30, 0, 0));
        assertEquals("none", source(), "an island without hotspots");
        assertEquals(List.of(), shapes());
    }

    @Test
    void theWayGoesWithTheGuess() {
        radar(POND);
        assertFalse(way().isEmpty());
        now += 90_000;
        game.ticks(2);
        assertEquals(List.of(), shapes(), "after 90 seconds");
        radar(POND);
        assertFalse(way().isEmpty());
        warp("hub");
        assertEquals(List.of(), shapes(), "after a warp");
        radar(POND);
        game.kernel().settings().set(Hotspots.RADAR, false);
        assertEquals(List.of(), shapes(), "with the switch off");
    }

    @Test
    void walkedPathsOffIsTheBeamAloneAndLaterWaysReachAPlayerWhoStandsStill() {
        learning.close();
        radar(POND);
        guessed(POND);
        assertEquals(List.of(), way());
        assertEquals(2, shapes().size());
        learning = paths.learn(Id.of("test.paths"));
        game.ticks(10);
        assertFalse(way().isEmpty());
        learning.close();
        game.ticks(2);
        assertEquals(List.of(), way());
    }

    @Test
    void theLineEndsAtTheLedgeAboveLava() {
        warp("crimson_isle");
        feet = new Vec3(-411.5, 79, -440.5);
        read();
        Vec3 lava = new Vec3(-415.5, 45, -441.5);
        radar(lava);
        Vec3 beam = guessed(lava);
        var way = way();
        assertFalse(way.isEmpty());
        assertEquals(beam, end(way.getLast()));
        assertEquals(Route.faint(ACCENT), ((Shape.Line) way.getLast()).argb());
        for (Shape s : way.subList(0, way.size() - 1)) assertTrue(end(s).y() > 60, "down into the lava: " + s);
    }

    @Test
    void onlyADeepMappedFallAtTheEndIsCut() {
        Vec3 a = new Vec3(0, 20, 0), b = new Vec3(4, 20, 0), c = new Vec3(4, 16, 0), d = new Vec3(5, 12, 0), e = new Vec3(9, 12, 0);
        var mapped = Collections.nCopies(4, Ground.MAPPED);
        var fall = new Route(List.of(a, b, c, d), true, d, mapped);
        assertEquals(List.of(a, b), HotspotWay.beforeFall(fall).points());
        assertEquals(d, HotspotWay.beforeFall(fall).target());
        for (var kept : List.of(new Route(List.of(a, b, c), true, c, mapped.subList(0, 3)), new Route(List.of(b, c, d, e), true, e, mapped),
                new Route(List.of(a, b, c, d), true, d))) assertSame(kept, HotspotWay.beforeFall(kept));
    }

    @Test
    void aLineAskedForGoesFirst() {
        var asked = new AskedWays(game);
        warp("hub");
        radar(TAG);
        var way = way();
        assertFalse(way.isEmpty());
        var guide = new AskedLine(game);
        guide.set(false);
        game.ticks(2);
        assertEquals(way, way());
        guide.set(true);
        game.ticks(2);
        assertEquals(List.of(), way());
        guessed(TAG);
        assertEquals(2, shapes().size(), "beam and name stay");
        int before = asked.count;
        feet = START.add(3, 0, 0);
        read();
        game.ticks(40);
        guessed(TAG);
        assertEquals(before, asked.count, "no way that is not drawn");
        guide.set(false);
        game.ticks(2);
        assertFalse(way().isEmpty());
        assertTrue(end(way().getFirst()).distanceTo(feet) < 8, "from where the player is now");
        assertTrue(ground().distanceTo(POND) < 1);

        guide.set(true);
        now += 1000;
        radar(TAG);
        guessed(TAG);
        assertEquals(List.of(), way(), "set before the radar");
        feet = beam().orElseThrow().add(9, 0, 0);
        read();
        assertEquals("none", source(), "there is there");
        guide.set(false);
        game.ticks(2);
        assertEquals(List.of(), shapes());
        feet = START;
        now += 1000;
        radar(TAG);
        guide.set(true);
        warp("hub");
        guide.set(false);
        game.ticks(2);
        assertEquals(List.of(), shapes(), "a warp ends it");
    }
}
