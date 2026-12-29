package io.github.maltenn.skyblockultimate.features.fishing;

import static io.github.maltenn.skyblockultimate.features.fishing.Wormholes.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Spot;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.core.render.RenderPlan;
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

class WormholesTest {
    private static final SkyblockItem ROD = new SkyblockItem("FISHING_ROD", Optional.empty(), "Fishing Rod",
            List.of(), 1, Optional.empty(), "FISHING ROD", false, Optional.empty(), 0, 0, false,
            Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    private final List<String> lines = new ArrayList<>();
    private ReplayHarness game;
    private Values values;
    private ValuePublisher<SkyblockItem> hand;
    private boolean available = true;
    private int watches;
    private long now = 100_000;

    @BeforeEach
    void start(@TempDir Path dir) {
        var fishing = new GeneratedModule().modules().iterator().next();
        var only = fishing.features().stream().filter(f -> f.id().value().equals("fishing.wormholes")).toList();
        assertEquals(1, only.size());
        game = ReplayHarness.withServices(dir, () -> Instant.ofEpochMilli(now),
                new ModuleDescriptor(fishing.id(), Set.of(), only));
        game.services().setParticles(new Particles() {
            public boolean available() { return true; }
            public boolean sentAvailable() { return available; }
            public Subscription watch(Set<String> types) { return fail("Client particles lack speed"); }
            public Subscription watchSent(Set<String> types) {
                assertEquals(Set.of("minecraft:enchant", "minecraft:portal"), types);
                assertEquals(1, ++watches);
                return () -> assertEquals(0, --watches);
            }
        });
        values = game.session().values();
        hand = values.publish(SkyblockValues.HELD_ITEM);
        values.observe(ValueKey.of("sbu.alert.line", String.class), v -> v.ifPresent(lines::add));
        game.kernel().settings().set(CLOSED_LINE, true);
        warp("lotus_atoll", 1);
    }

    private void warp(String mode, int profile) {
        now += 6000;
        game.warp("mini" + now, mode, profile == 1 ? "Apple" : "Banana",
                "00000000-0000-0000-0000-00000000000" + profile);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private List<Map<String, Object>> listen(Id id) {
        List<Map<String, Object>> events = new ArrayList<>();
        game.services().triggers().listen(id, events::add);
        return events;
    }

    private void scan(SeenEntity... bodies) {
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of(bodies)));
    }

    private SeenEntity hook(double x, String owner) {
        return new SeenEntity(9, SeenEntity.BODY, "minecraft:fishing_bobber", x, 64, 0, .2, .2, owner, 1L);
    }

    private void spot(double x) {
        for (int i = 0; i < 9; i++) {
            now += 150;
            Vec3 p = new Vec3(x + (i == 0 ? 0 : i % 2 == 0 ? 2 : -2), 64, 0);
            game.kernel().events().post(new ParticleSent("minecraft:portal", p, p, 5, .25f, false, now));
        }
        scan();
    }

    private void chat() {
        game.accept(new Facts.Chat(GameText.of("Your Wormhole closed up..."), false));
    }

    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }

    @Test
    void hiddenPacketsStillRefreshOnlyTheConfirmedRimUntilSilence() {
        hand.set(ROD);
        var settings = game.kernel().settings();
        settings.set(HIDE_PARTICLES, true);
        Vec3 edge = new Vec3(14, 64, 0);
        game.kernel().events().post(new ParticleSent("minecraft:portal", edge, edge, 5, .25f, false, now));
        scan();
        assertFalse(hidden("portal", 14));
        spot(12);
        assertTrue(hidden("portal", 14));
        assertTrue(hidden("enchant", 10));
        for (String type : List.of("fishing", "splash", "witch")) assertFalse(hidden(type, 14));
        assertFalse(hidden("portal", 12));
        assertFalse(hidden("portal", 14.5));
        now += 3500;
        game.kernel().events().post(new ParticleSent("minecraft:enchant", edge, edge, 4, -1.2f, false, now));
        now += 3999;
        game.ticks(2);
        assertEquals(1L, values.get(COUNT).orElseThrow());
        assertTrue(hidden("portal", 14));
        now++;
        game.ticks(2);
        assertFalse(hidden("portal", 14));
        assertTrue(shapes().isEmpty());
    }

    private boolean hidden(String type, double x) {
        var spots = game.services().renderLimits().current().local().particles();
        return RenderPlan.nearSpot(spots.toArray(Spot[]::new), "minecraft:" + type, x, 64, 0);
    }

    @Test
    void fillAndCleanupFollowLiveRingsThroughClosureAndWarp() {
        hand.set(ROD);
        spot(12);
        assertFalse(hidden("portal", 14));
        var settings = game.kernel().settings();
        settings.set(HIDE_PARTICLES, true);
        assertTrue(hidden("portal", 14));
        settings.set(FILL, true);
        assertEquals(new Shape.Round(new Vec3(12, 64, 0), 2, 0xFFC18AFF, false), shapes().getFirst());
        settings.set(RING, false);
        assertFalse(hidden("portal", 14));
        assertEquals(1, shapes().size());
        settings.set(RING, true);
        spot(24);
        scan(hook(12, "own"));
        chat();
        assertFalse(hidden("portal", 14));
        assertTrue(hidden("portal", 26));
        warp("lotus_atoll", 1);
        assertFalse(hidden("portal", 26));
    }

    @Test
    void localClutterAndGeneralFiltersHaveIndependentLifetimes() {
        hand.set(ROD);
        spot(12);
        var limits = game.services().renderLimits();
        var clutter = limits.apply(new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, false, false, false,
                new RenderLimits.FishingFocus(Set.of("minecraft:splash"), 6, Set.of(), 0)));
        var rules = new RenderLimits.ParticleRules(Map.of("minecraft:portal", 0), Set.of(), 0, 0,
                RenderLimits.BlockBursts.KEEP, false);
        var general = limits.apply(new Limits(false, 0, 0, List.of(), 0, 0, false, Set.of(), 100,
                false, false, false, RenderLimits.FishingFocus.NONE, RenderLimits.OtherHooks.NONE,
                RenderLimits.Distances.NONE, rules));
        var settings = game.kernel().settings();
        settings.set(HIDE_PARTICLES, true);
        assertTrue(hidden("portal", 14));
        settings.set(HIDE_PARTICLES, false);
        assertFalse(hidden("portal", 14));
        assertFalse(RenderPlan.drawParticle("minecraft:portal", 2, limits.current(), .5));
        assertTrue(limits.current().fishingFocus().particles().contains("minecraft:splash"));
        settings.set(HIDE_PARTICLES, true);
        general.close();
        clutter.close();
        assertTrue(hidden("portal", 14));
        settings.set(Setting.toggle("fishing.wormholes.enabled", true), false);
        game.kernel().features().refresh();
        assertFalse(hidden("portal", 14));
    }

    @Test
    void idleAndOffIslandReleaseDemand() {
        assertEquals(0, watches);
        hand.set(ROD);
        assertEquals(1, watches);
        scan(hook(2, "own"));
        hand.clear();
        scan();
        now += 59_999;
        game.ticks(2);
        assertEquals(1, watches);
        now++;
        game.ticks(2);
        assertEquals(0, watches);
        for (String island : List.of("foraging_2", "hub", "kuudra")) {
            warp(island, 1);
            hand.set(ROD);
            assertEquals(0, watches);
        }
        warp("crimson_isle", 1);
        hand.set(ROD);
        assertEquals(1, watches);
        spot(30);
        assertTrue(values.get(CARD).isEmpty());
        assertEquals(30L, values.get(DISTANCE).orElseThrow());
    }

    @Test
    void unavailablePacketsAndSharedEvents() {
        available = false;
        hand.set(ROD);
        spot(12);
        chat();
        assertEquals(0, watches);
        assertTrue(lines.isEmpty());
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(COUNT).isEmpty());
        assertTrue(values.get(IN).isEmpty());
        assertTrue(values.get(CARD).isEmpty());
        assertTrue(values.get(DISTANCE).isEmpty());
    }

    @Test
    void measuredEdgeAndOwnHookOnly() {
        var seen = listen(SEEN);
        var entered = listen(ENTERED);
        var closed = listen(CLOSED);
        hand.set(ROD);
        now += 5000;
        spot(12);
        assertEquals(1, seen.size());
        assertEquals(12L, seen.getFirst().get("distance"));
        assertEquals(1L, values.get(COUNT).orElseThrow());
        assertEquals(12L, values.get(DISTANCE).orElseThrow());
        assertEquals(33, shapes().size());
        for (Shape shape : shapes()) {
            if (shape instanceof Shape.Line line) {
                assertFalse(line.throughWalls());
                assertEquals(64, line.from().y());
                assertEquals(0xFFC18AFF, line.argb());
            } else {
                var label = assertInstanceOf(Shape.Label.class, shape);
                assertEquals("Wormhole", label.text());
                assertFalse(label.throughWalls());
                assertTrue(label.showDistance());
            }
        }
        scan(hook(12, "other"));
        assertFalse(values.get(IN).orElseThrow());
        scan(hook(15.5, "own"));
        assertEquals(1.5, values.get(CARD).orElseThrow().outside());
        scan(hook(14.25, "own"));
        scan(hook(12, "own"));
        assertTrue(values.get(IN).orElseThrow());
        assertTrue(values.get(CARD).orElseThrow().inside());
        assertEquals(0xFF7BE87B, assertInstanceOf(Shape.Line.class, shapes().getFirst()).argb());
        assertEquals(List.of(Map.of("distance", 12L)), entered);
        assertEquals(1, seen.size());
        chat();
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(CARD).isEmpty());
        assertEquals(List.of(Map.of()), closed);
        assertEquals(List.of("Your wormhole closed"), lines);
    }

    @Test
    void onlyLastFishedRingIsRemovedAndSettingsAreIndependent() {
        hand.set(ROD);
        game.kernel().settings().set(LEARN, false);
        spot(12);
        spot(24);
        assertEquals(List.of(24L), values.get(CARD).orElseThrow().others());
        assertEquals(0, values.get(CARD).orElseThrow().learned());
        scan(hook(24, "own"));
        chat();
        assertEquals(1L, values.get(COUNT).orElseThrow());
        assertEquals(12L, values.get(DISTANCE).orElseThrow());
        game.kernel().settings().set(RING, false);
        assertEquals(1, shapes().size());
        game.kernel().settings().set(LABEL, false);
        assertTrue(shapes().isEmpty());
        game.kernel().settings().set(HUD, false);
        assertTrue(values.get(CARD).isEmpty());
        assertEquals(1L, values.get(COUNT).orElseThrow());
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/14/26 m1A"))));
        assertEquals("m1A", values.get(SkyblockValues.SERVER).orElseThrow());
        assertTrue(values.get(COUNT).isEmpty());
        assertEquals(1, watches);
    }

    @Test
    void silenceIsNotClosureAndLineIsOptional() {
        var closed = listen(CLOSED);
        hand.set(ROD);
        spot(12);
        scan(hook(12, "own"));
        now += 4000;
        game.ticks(2);
        assertTrue(shapes().isEmpty());
        assertTrue(lines.isEmpty());
        assertTrue(closed.isEmpty());
        chat();
        assertEquals(List.of("Your wormhole closed"), lines);
        assertEquals(1, closed.size());
        game.kernel().settings().set(CLOSED_LINE, false);
        spot(10);
        scan(hook(10, "own"));
        chat();
        assertEquals(1, lines.size());
        assertEquals(2, closed.size());
        assertTrue(shapes().isEmpty());
    }

    @Test
    void warpKeepsOnlyPersonalHistoryAndResetsBaseline() {
        var seen = listen(SEEN);
        var closed = listen(CLOSED);
        game.kernel().settings().set(SEEN_SPOTS, true);
        hand.set(ROD);
        spot(12);
        scan(hook(12, "own"));
        scan(hook(12, "own"));
        var tracker = game.services().trackers().tracker(Id.of("fishing.wormholes"));
        assertEquals("v1;12,64,0,1", tracker.label("spots.lotus_atoll").orElseThrow());
        assertEquals(33, own().size());
        warp("hub", 1);
        assertEquals(0, watches);
        assertTrue(shapes().isEmpty());
        warp("lotus_atoll", 1);
        hand.set(ROD);
        scan();
        assertEquals(1, watches);
        assertEquals(1, own().size());
        var label = assertInstanceOf(Shape.Label.class, own().getFirst());
        assertEquals("Wormhole seen here", label.text());
        assertFalse(label.throughWalls());
        spot(12);
        assertTrue(seen.isEmpty());
        assertTrue(closed.isEmpty());
        assertTrue(lines.isEmpty());
        warp("lotus_atoll", 2);
        hand.set(ROD);
        scan();
        assertTrue(own().isEmpty());
        assertTrue(values.get(COUNT).isEmpty());
    }

    /** Without the places that come with the mod. */
    private List<Shape> own() {
        return shapes().stream().filter(s -> !(s instanceof Shape.Label l && l.text().equals("Wormhole may open"))).toList();
    }

    private List<String> texts() {
        return shapes().stream().filter(Shape.Label.class::isInstance).map(s -> ((Shape.Label) s).text()).sorted().toList();
    }

    @Test
    void listedPlacesShowOnlyWithSeenSpotsAndAwayFromLiveAndOwnOnes() {
        // Beside two of the listed places in the Crimson Isle, 24 blocks apart. The next one is further than 64.
        Vec3 pool = new Vec3(-273.5, 100, -753.5), feet = pool.add(3, 0, 0);
        warp("crimson_isle", 1);
        hand.set(ROD);
        var tracker = game.services().trackers().tracker(Id.of("fishing.wormholes"));
        at(feet);
        assertTrue(shapes().isEmpty(), "off: nothing, as before");
        game.kernel().settings().set(SEEN_SPOTS, true);
        long near = FishingPlaces.of(FishingPlaces.WORMHOLE, "crimson_isle").stream().filter(p -> p.distanceTo(feet) <= 64).count();
        assertTrue(near > 0);
        assertEquals(Collections.nCopies((int) near, "Wormhole may open"), texts());
        assertTrue(shapes().stream().noneMatch(s -> ((Shape.Label) s).throughWalls()));
        assertTrue(values.get(COUNT).isEmpty());
        assertTrue(values.get(CARD).isEmpty());
        assertEquals("", tracker.label("spots.crimson_isle").orElse(""));

        Vec3 own = pool.add(-5, 0, 0);
        for (int i = 0; i < 9; i++) {
            now += 150;
            Vec3 p = own.add(i == 0 ? 0 : i % 2 == 0 ? 2 : -2, 0, 0);
            game.kernel().events().post(new ParticleSent("minecraft:portal", p, p, 5, .25f, false, now));
        }
        at(feet);
        assertEquals(near, texts().size());
        assertTrue(texts().contains("Wormhole"));
        assertEquals(1, values.get(CARD).orElseThrow().learned());
        now += 4000;
        game.ticks(2);
        assertEquals(near, texts().size());
        assertTrue(texts().contains("Wormhole seen here"), "the own place instead of the listed one");
        String saved = tracker.label("spots.crimson_isle").orElseThrow();
        assertEquals(1, saved.chars().filter(c -> c == ';').count());

        warp("crimson_isle", 1);
        hand.set(ROD);
        at(feet);
        assertEquals(near, texts().size());
        assertTrue(texts().contains("Wormhole seen here"));
        assertEquals(saved, tracker.label("spots.crimson_isle").orElseThrow());
        game.kernel().settings().set(SEEN_SPOTS, false);
        assertTrue(shapes().isEmpty());
        hand.clear();
        game.ticks(2);
        assertEquals(0, watches);
    }

    private void at(Vec3 feet) {
        game.accept(new Facts.Entities("Me", feet.x(), feet.y(), feet.z(), List.of()));
    }

    private SeenEntity arrow(double x, double z) {
        return new SeenEntity(70, SeenEntity.ARROW, "text", 0, 65, 0, 0, 0, null, null, x, z);
    }

    @Test
    void frogglesArrowLeadsToTheOpenWormholeItPointsAt() {
        var distance = ValueKey.of("fishing.wormhole_froggles_distance", Long.class);
        hand.set(ROD);
        spot(30);
        scan(arrow(0, 1));
        long shapes = shapes().size();
        scan(arrow(1, 0));
        assertEquals(30L, values.get(distance).orElseThrow());
        assertEquals(shapes + 2, shapes().size());
        game.kernel().settings().set(FROGGLES, false);
        scan(arrow(1, 0));
        assertTrue(values.get(distance).isEmpty());
        game.kernel().settings().set(FROGGLES, true);
        scan(arrow(1, 0));
        assertTrue(values.get(distance).isPresent());
        warp("lotus_atoll", 1);
        assertTrue(values.get(distance).isEmpty());
    }
}
