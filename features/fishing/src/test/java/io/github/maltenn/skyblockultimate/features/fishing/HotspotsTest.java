package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HotspotsTest {
    private static final ValueKey<String> LINE = ValueKey.of("sbu.alert.line", String.class);
    private static final String DUST = "minecraft:dust", FLAME = "minecraft:flame";
    private static final Vec3 EYE = HotspotTrailTest.ORIGIN;
    private final Set<String> watched = new HashSet<>();
    private ReplayHarness game;
    private Values values;
    private ValuePublisher<SkyblockItem> hand;
    private boolean packets = true;
    private long now = 1000;

    @BeforeEach
    void start(@TempDir Path dir) {
        game = ReplayHarness.withServices(dir, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new)).showNotices();
        game.services().setParticles(new Particles() {
            public boolean available() { return true; }
            public boolean sentAvailable() { return packets; }
            public Subscription watch(Set<String> types) {
                watched.addAll(types);
                return () -> watched.removeAll(types);
            }
            public Subscription watchSent(Set<String> types) { return watch(types); }
        });
        values = game.session().values();
        hand = values.publish(SkyblockValues.HELD_ITEM);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("mini1", "fishing_1");
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void location(String server, String mode) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, mode, null));
    }

    private static SkyblockItem item(String id, String... lore) {
        return new SkyblockItem(id, Optional.empty(), id, List.of(lore), 1, Optional.empty(),
                id.endsWith("_ROD") ? "FISHING ROD" : "", false, Optional.empty(), 0, 0, false,
                Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    private void rod() { hand.set(item("FISHING_ROD")); }

    private List<Map<String, Object>> listen(Id id) {
        List<Map<String, Object>> events = new ArrayList<>();
        game.services().triggers().listen(id, events::add);
        return events;
    }

    private void toggle(boolean enabled) {
        game.kernel().settings().set(Setting.toggle("fishing.hotspots.enabled", true), enabled);
        game.kernel().features().refresh();
    }

    private void read(double player, SeenEntity... entities) {
        game.accept(new Facts.Entities("Me", player, 64, 0, List.of(entities)));
    }

    private SeenEntity tag(int id, double x) {
        return new SeenEntity(id, SeenEntity.NAME_TAG, "HOTSPOT", x, 65, 0, .5, 1);
    }

    private SeenEntity bonus(int id, double x) {
        return new SeenEntity(id + 1, SeenEntity.NAME_TAG, "+5\uE021 Sea Creature Chance", x, 64.5, 0, .5, 1);
    }

    private SeenEntity hook(String owner, double x) {
        return new SeenEntity(55, SeenEntity.BODY, "minecraft:fishing_bobber", x, 64, 0, .2, .2, owner, 1L);
    }

    private void spot(SeenEntity hook) { read(0, tag(1, 18), bonus(1, 18), hook); }

    private List<Shape> shapes() { return game.services().worldShapes().shapes(); }

    @Test
    void cleanupNeedsMeasuredVisibleRingsAndSmokeOnlyOnCrimson() {
        var settings = game.kernel().settings();
        var limits = game.services().renderLimits();
        for (String mode : List.of("fishing_1", "crimson_isle")) {
            location("mini2" + mode, mode);
            rod();
            spot(hook("own", 18));
            settings.set(Hotspots.HIDE_PARTICLES, true);
            assertTrue(limits.current().local().particles().isEmpty());
            boolean water = mode.equals("fishing_1");
            String type = water ? DUST : "minecraft:smoke";
            for (int i = 0; i < 8; i++)
                game.kernel().events().post(new ParticleSent(type, new Vec3(20, 64, 0), new Vec3(1, 0, 0),
                        water ? 0 : 2, Float.NaN, false, now, water ? 0xFF69B4 : -1));
            spot(hook("own", 18));
            var rim = limits.current().local().particles().iterator().next();
            assertEquals(2, rim.ringRadius());
            assertEquals(Set.of(type), rim.types());
            assertEquals(water ? 0xFF69B4 : -1, rim.color(), "Dust of a pet or armor stays");
            for (var option : List.of(Hotspots.HIDE_PARTICLES, Hotspots.RING, Hotspots.MARKERS)) {
                settings.set(option, false);
                assertTrue(limits.current().local().particles().isEmpty());
                settings.set(option, true);
                assertFalse(limits.current().local().particles().isEmpty());
            }
            read(0);
            now += 1100;
            read(0);
            assertTrue(limits.current().local().particles().isEmpty());
        }
    }

    @Test
    void sharedReadQuietUntilFishingAndOnlyOwnBobberCounts() {
        var shared = game.session().mobs().need();
        var entered = listen(Hotspots.ENTERED);
        spot(hook("", 18));
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(Hotspots.CARD).isEmpty());
        assertEquals(1L, values.get(Hotspots.COUNT).orElseThrow());
        rod();
        shared.close();
        assertTrue(values.get(Hotspots.CARD).isPresent());
        assertEquals(1, shapes().size());
        var label = assertInstanceOf(Shape.Label.class, shapes().getFirst());
        assertTrue(label.showDistance() && label.throughWalls());
        assertFalse(values.get(Hotspots.IN).orElseThrow());
        assertTrue(values.get(Hotspots.BONUS).isEmpty());
        spot(hook("own", 18));
        assertEquals("Sea Creature Chance +5", values.get(Hotspots.BONUS).orElseThrow());
        assertTrue(values.get(Hotspots.IN).orElseThrow());
        hand.set(item("FISHING_ROD", "\u0FC9 Hotspot Sinker"));
        assertEquals("Sea Creature Chance +10 (Sinker)", values.get(Hotspots.CARD).orElseThrow().main().label());
        assertTrue(watched.contains(DUST));
        for (int i = 0; i < 8; i++)
            game.kernel().events().post(new ParticleSent(DUST, new Vec3(20, 64, 0), new Vec3(1, 0, 0), 0, false, now));
        spot(hook("own", 18));
        assertEquals(33, shapes().size());
        var line = assertInstanceOf(Shape.Line.class, shapes().getLast());
        assertEquals(0xFF7BE87B, line.argb());
        assertEquals(64, line.from().y());
        assertFalse(line.throughWalls());
        assertEquals(1, entered.size());
        spot(hook("own", 21.5));
        assertEquals(1.5, values.get(Hotspots.CARD).orElseThrow().outside());
        game.kernel().settings().set(Hotspots.RING, false);
        assertEquals(1, shapes().size());
        use("HOTSPOT_RADAR");
        toggle(false);
        assertTrue(watched.isEmpty());
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(Hotspots.COUNT).isEmpty());
        assertTrue(values.get(Hotspots.CARD).isEmpty());
    }

    @Test
    void goneOnceEvenWithoutRodAndNoBaselineEntry() {
        var gone = listen(Hotspots.GONE);
        var entered = listen(Hotspots.ENTERED);
        rod();
        spot(hook("own", 18));
        hand.clear();
        assertTrue(entered.isEmpty());
        read(0);
        now += 999;
        read(0);
        assertTrue(gone.isEmpty());
        now++;
        read(0);
        read(0);
        assertEquals(1, gone.size());
        assertEquals("Sea Creature Chance hotspot is gone", values.get(LINE).orElseThrow());
        assertTrue(watched.isEmpty());
        assertTrue(values.get(Hotspots.CARD).isEmpty());
    }

    @Test
    void quietAfterThirtySecondsAndDemandEndsAtSixty() {
        rod();
        spot(hook("own", 18));
        hand.clear();
        var gone = listen(Hotspots.GONE);
        now += 30_001;
        read(0);
        now += 1000;
        read(0);
        assertTrue(gone.isEmpty());
        read(0, tag(3, 8));
        assertTrue(values.get(Hotspots.CARD).isPresent());
        now += 29_000;
        game.ticks(2);
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(Hotspots.CARD).isEmpty());
    }

    @Test
    void learnedDisabledAndRadarCancelledBySetting() {
        rod();
        game.kernel().settings().set(Hotspots.LEARN, false);
        read(40, tag(1, 83));
        toggle(false);
        toggle(true);
        game.kernel().settings().set(Hotspots.LEARN, true);
        read(0);
        use("HOTSPOT_RADAR");
        flames();
        assertEquals("guess", values.get(Hotspots.SOURCE).orElseThrow());
        game.kernel().settings().set(Hotspots.RADAR, false);
        assertTrue(values.get(Hotspots.SOURCE).isEmpty());
        assertTrue(shapes().isEmpty());
        assertFalse(watched.contains(FLAME));
    }

    @Test
    void rangeServerAndNonParticipationStaySilent() {
        rod();
        var gone = listen(Hotspots.GONE);
        spot(hook("own", 18));
        read(-25);
        now += 1100;
        read(0);
        spot(hook("own", 18));
        read(0);
        location("mini2", "fishing_1");
        now += 1100;
        read(0);
        spot(hook("", 18));
        read(0);
        now += 1100;
        read(0);
        assertTrue(gone.isEmpty());
        assertTrue(values.get(LINE).isEmpty());
    }

    @Test
    void spawnRequiresFreshNearbyWantedBonus() {
        rod();
        var seen = listen(Hotspots.SEEN);
        read(0);
        spot(hook("", 18));
        game.kernel().settings().set(Hotspots.SPAWN_LINE, true);
        location("mini2", "fishing_1");
        spot(hook("", 18));
        read(0, tag(3, 45), bonus(3, 45));
        read(30, tag(3, 45), bonus(3, 45));
        game.kernel().settings().set(Hotspots.WANTED, "double hook");
        read(0, tag(5, 12), bonus(5, 12));
        game.kernel().settings().set(Hotspots.WANTED, "TREASURE,sea Creature");
        read(0, tag(7, 18));
        assertTrue(seen.isEmpty());
        read(0, tag(7, 18), bonus(7, 18));
        read(0, tag(7, 18), bonus(7, 18));
        assertEquals(1, seen.size());
        assertEquals("Sea Creature Chance hotspot · 18 m", values.get(LINE).orElseThrow());
    }

    private void use(String id) {
        game.kernel().events().post(new ItemUsed(item(id), EYE, new Vec3(1, 0, 0), now));
    }

    private void flames() {
        for (int i = 0; i < 15; i++) {
            Vec3 p = HotspotTrailTest.sample(HotspotTrailTest.TARGET, 0, 0, i);
            now += 40;
            if (packets) game.kernel().events().post(new ParticleSent(FLAME, p, new Vec3(0, 0, 0), 1, false, now));
            else game.kernel().events().post(new ParticleSeen(FLAME, p, now));
        }
        now += 400;
        game.ticks(2);
    }

    @Test
    void radarWindowBeamTakeoverAndExpiry() {
        rod();
        read(0);
        flames();
        use("OTHER");
        flames();
        assertTrue(values.get(Hotspots.SOURCE).isEmpty());
        use("HOTSPOT_RADAR");
        assertTrue(watched.contains(FLAME));
        flames();
        assertEquals("guess", values.get(Hotspots.SOURCE).orElseThrow());
        assertEquals(80L, values.get(Hotspots.GUESS_DISTANCE).orElseThrow());
        assertTrue(shapes().stream().anyMatch(Shape.Beam.class::isInstance));
        now += 500;
        game.ticks(2);
        assertFalse(watched.contains(FLAME));
        read(40, tag(1, 82), bonus(1, 82));
        assertTrue(values.get(Hotspots.SOURCE).isEmpty());
        use("HOTSPOT_RADAR");
        flames();
        assertEquals("live", values.get(Hotspots.SOURCE).orElseThrow());
        read(75, tag(1, 82), bonus(1, 82));
        assertTrue(values.get(Hotspots.SOURCE).isEmpty());
        read(40, tag(1, 82));
        use("HOTSPOT_RADAR");
        flames();
        now += 90_000;
        game.ticks(2);
        assertTrue(values.get(Hotspots.SOURCE).isEmpty());
    }

    @Test
    void learnedSurvivesRestartOnSameIslandOnlyAndClientFallbackWorks() {
        packets = false;
        rod();
        read(40, tag(1, 83));
        for (int i = 0; i < 8; i++) game.kernel().events().post(new ParticleSeen(DUST, new Vec3(85, 64, 0), now));
        read(40, tag(1, 83));
        assertEquals(33, shapes().size());
        toggle(false);
        toggle(true);
        read(0);
        use("HOTSPOT_RADAR");
        flames();
        assertEquals("seen", values.get(Hotspots.SOURCE).orElseThrow());
        assertEquals(83L, values.get(Hotspots.GUESS_DISTANCE).orElseThrow());
        for (String mode : List.of("hub", "combat_1", "winter", "foraging_1", "foraging_3")) {
            location("mini3", mode);
            read(0);
            use("HOTSPOT_RADAR");
            flames();
            assertEquals("guess", values.get(Hotspots.SOURCE).orElseThrow(), mode);
        }
        location("mini4", "mining_1");
        assertTrue(values.get(Hotspots.COUNT).isEmpty());
        assertTrue(watched.isEmpty());
    }

    @Test
    void learnedSpotsFollowTheProfile() {
        var tracker = game.services().trackers().tracker(Id.of("fishing.hotspots"));
        rod();
        read(0, tag(1, 18), bonus(1, 18));
        String early = tracker.label("spots.backwater_bayou").orElseThrow();
        game.accept(new Facts.Chat(GameText.of("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16"), false));
        read(0);
        read(0, tag(9, 60), bonus(9, 60));
        String own = tracker.label("spots.backwater_bayou").orElseThrow();
        assertEquals(1, own.chars().filter(c -> c == ';').count(), own);
        assertNotEquals(early, own);
    }
}
