package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.CreeperBeams.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.CreeperScan.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.testkit.SafeMarks;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.world.AreaFact;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CreeperBeamsTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;

    private final Set<String> watched = new HashSet<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, InstantSource.fixed(Instant.EPOCH),
                RealRooms.withoutDetection());
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.services().setBlockChanges(new BlockChanges() {
            public boolean available() { return true; }
            public io.github.maltenn.skyblockultimate.api.event.Subscription watch(Set<String> ids) {
                watched.addAll(ids);
                return watched::clear;
            }
        });
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "dungeon", null));
        assertTrue(game.session().mobs().wideReach().isEmpty());
        assertTrue(watched.isEmpty());
        assertFalse(game.session().mobs().watchedBodies().contains(CREEPER));
        tab("✦");
        assertTrue(game.session().mobs().watchedBodies().contains(CREEPER));
        assertEquals(IDS, watched);
        assertEquals(new io.github.maltenn.skyblockultimate.domain.world.MobState.Wide(IDS, 32, 12),
                game.session().mobs().wideReach().orElseThrow());
    }

    private void tab(String state) {
        game.accept(DungeonsTest.tab("10", 2, 1, 0, "Creeper Beams: [" + state + "]"));
        game.ticks(5);
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private List<Map<String, Object>> listen(String suffix) {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("dungeon.creeper_" + suffix), events::add);
        return events;
    }

    private final Vec3 a = new Vec3(-6, 1, 0);
    private final Vec3 b = new Vec3(6, 1, 0);
    private final Vec3 c = new Vec3(0, 1, -6);
    private final Vec3 d = new Vec3(0, 1, 6);

    private void scan(int x) {
        var rows = new ArrayList<SeenEntity>();
        rows.add(new SeenEntity(1, SeenEntity.BODY, CREEPER, .5, 1, .5, .6, 2));
        for (var p : List.of(new Vec3(0,0,0), a,b,c,d))
            rows.add(new SeenEntity(0, SeenEntity.BLOCK, LANTERN, p.x(), p.y(), p.z(), 1, 1));
        game.accept(new Facts.Entities("Me", x, 1, 0, rows));
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void dark(Vec3 p) {
        game.kernel().events().post(new BlockChanged(LANTERN, PRISMARINE, p, 1));
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private List<Shape> shapes() {
        return game.services().worldShapes().shapes();
    }

    private void cleared() {
        assertFalse(game.session().mobs().watchedBodies().contains(CREEPER));
        assertTrue(game.session().mobs().wideReach().isEmpty());
        assertTrue(watched.isEmpty());
        assertTrue(shapes().isEmpty());
        assertSame(Element.EMPTY, content(values));
        for (var key : List.of(DONE, TOTAL, EXACT, HIGH)) assertTrue(values.get(key).isEmpty());
    }

    @Test
    void planProgressSettingsAndCompletion() {
        var found = listen("found");
        var beam = listen("beam");
        var done = listen("done");
        scan(5);
        scan(5);
        assertEquals("plan", values.get(STATE).orElseThrow());
        assertEquals(List.of(Map.of("beams", 2L, "exact", true)), found);
        assertEquals(10, shapes().size());
        SafeMarks.words(game, "Next", "Next");
        assertTrue(shapes().stream().allMatch(s -> switch (s) {
            case Shape.Label l -> !l.throughWalls();
            case Shape.Outline o -> !o.throughWalls();
            case Shape.Line l -> !l.throughWalls();
            default -> false;
        }));
        settings.set(COLOR_NEXT, "112233");
        assertTrue(shapes().contains(new Shape.Outline(Box.block(6,1,0), 0xFF112233, false, false)));
        settings.set(MARKS, false);
        assertTrue(shapes().isEmpty());
        settings.set(MARKS, true);
        assertNotSame(Element.EMPTY, content(values));
        settings.set(HUD, false);
        assertSame(Element.EMPTY, content(values));
        assertEquals(2L, values.get(TOTAL).orElseThrow());
        dark(a);
        assertTrue(beam.isEmpty());
        dark(b);
        dark(b);
        assertEquals(1L, values.get(DONE).orElseThrow());
        assertEquals(List.of(Map.of("done", 1L, "left", 1L)), beam);
        assertEquals(5, shapes().size());
        settings.set(SHOW_DONE, true);
        assertEquals(7, shapes().size());
        tab("✔");
        tab("✔");
        assertEquals("done", values.get(STATE).orElseThrow());
        assertEquals(List.of(Map.of("seconds", 0L, "beams", 1L)), done);
        cleared();
    }

    @Test
    void initiallyDarkEndpointNeedsItsPartnerAndCanRevert() {
        var beam = listen("beam");
        var found = listen("found");
        var rows = new ArrayList<SeenEntity>();
        rows.add(new SeenEntity(1, SeenEntity.BODY, CREEPER, .5, 1, .5, .6, 2));
        rows.add(new SeenEntity(0, SeenEntity.BLOCK, LANTERN, 0, 0, 0, 1, 1));
        rows.add(new SeenEntity(0, SeenEntity.BLOCK, PRISMARINE, -6, 1, 0, 1, 1));
        rows.add(new SeenEntity(0, SeenEntity.BLOCK, LANTERN, 6, 1, 0, 1, 1));
        game.accept(new Facts.Entities("Me", 0, 1, 0, rows));
        assertEquals(0L, values.get(DONE).orElseThrow());
        dark(b);
        assertEquals(1, beam.size());
        game.kernel().events().post(new BlockChanged(PRISMARINE, LANTERN, b, 2));
        assertEquals(0L, values.get(DONE).orElseThrow());
        assertEquals(5, shapes().size());
        assertEquals(1, found.size());
    }

    @Test
    void offPlanLinkRemovesStrandedPartners() {
        var off = listen("off_plan");
        scan(0);
        dark(a);
        dark(c);
        assertEquals(List.of(Map.of("left", 0L)), off);
        assertEquals(1L, values.get(TOTAL).orElseThrow());
        assertEquals(1L, values.get(DONE).orElseThrow());
        assertTrue(shapes().isEmpty());
        tab("✖");
        cleared();
        assertTrue(values.get(STATE).isEmpty());
    }

    @Test
    void stableSleepAndWake() {
        for (int i = 0; i < 10; i++) scan(0);
        assertTrue(game.session().mobs().wideReach().isPresent());
        scan(0);
        assertTrue(game.session().mobs().wideReach().isEmpty());
        scan(9);
        assertTrue(game.session().mobs().wideReach().isPresent());
        for (int i = 0; i < 10; i++) scan(9);
        assertTrue(game.session().mobs().wideReach().isEmpty());
        dark(a);
        dark(b);
        assertEquals(1L, values.get(DONE).orElseThrow());
        assertTrue(game.session().mobs().wideReach().isEmpty());
        dark(new Vec3(15,20,0));
        assertTrue(game.session().mobs().wideReach().isPresent());
    }

    @Test
    void theRoomGivesTheMiddleAndTheLanternsAboveReach() {
        var frame = RealRooms.frames().get(3);
        var info = values.publish(DungeonRooms.INFO);
        info.set(RealRooms.info(CreeperPlaces.ROOM, frame));
        var high = RealRooms.at(frame, 15, 84, 13);
        var requests = game.session().mobs().areaRequests();
        assertTrue(requests.stream().anyMatch(r -> r.min().equals(high)), requests.toString());
        var base = RealRooms.at(frame, 15, 74, 15);
        var rows = List.of(new SeenEntity(0, SeenEntity.BLOCK, LANTERN, base.x(), base.y(), base.z(), 1, 1),
                AreaFact.encode(new BlockArea(high, 1, 1, 1, List.of(LANTERN))));
        // No creeper in sight, and the pair is still found.
        game.accept(new Facts.Entities("Me", base.x() + 4, 69, base.z(), rows));
        assertEquals("plan", values.get(STATE).orElseThrow());
        assertEquals(1L, values.get(TOTAL).orElseThrow());
        assertTrue(values.get(EXACT).orElseThrow());
        assertEquals(0L, values.get(HIGH).orElseThrow());
        info.clear();
        tab("✖");
        cleared();
        assertTrue(game.session().mobs().areaRequests().stream().noneMatch(r -> r.min().equals(high)));
    }

    @Test
    void disableAndLeave() {
        scan(0);
        var enabled = Setting.toggle("dungeons.creeper.enabled", true);
        settings.set(enabled, false);
        game.kernel().features().refresh();
        assertTrue(values.get(STATE).isEmpty());
        cleared();
        settings.set(enabled, true);
        game.kernel().features().refresh();
        scan(0);
        assertTrue(values.get(STATE).isPresent());
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "hub", null));
        assertTrue(values.get(STATE).isEmpty());
        cleared();
    }
}
