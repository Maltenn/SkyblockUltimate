package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.world.TimiteSignals.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.world.RiftTimite.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

class RiftTimiteTest {
    private final Vec3 p = new Vec3(1, 64, 0);
    private final List<Map<String, Object>> events = new ArrayList<>();
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private ValuePublisher<SkyblockItem> held;
    private long now;
    private int watches, closed;

    @BeforeEach
    void boot(@TempDir Path folder) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(), m.dependsOn(),
                m.features().stream().filter(f -> f.id().equals(Id.of("world.rift_timite"))).toList()))
                .toArray(ModuleDescriptor[]::new);
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now), modules);
        game.services().setBlockChanges(new BlockChanges() {
            public boolean available() { return true; }
            public Subscription watch(Set<String> ids) {
                assertEquals(BLOCKS, ids);
                assertEquals(1, ++watches);
                return () -> { closed++; watches--; };
            }
        });
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(new Vec3(.5, 64.5, .5)); }
        });
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().settings();
        held = values.publish(SkyblockValues.HELD_ITEM);
        for (Id id : List.of(EVOLVED, MINED, CRAFTABLE)) game.services().triggers().listen(id, events::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("mini1A", "rift");
    }

    @AfterEach
    void healthy() { assertEquals(List.of(), game.errors()); }

    private void location(String server, String mode) {
        game.accept(new Facts.Location(server, "SKYBLOCK", null, mode, null));
    }

    private void area(String name) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("\u23e3 " + name))));
    }

    private List<Shape> shapes() {
        var shapes = game.services().worldShapes().shapes();
        for (Shape shape : shapes) {
            if (shape instanceof Shape.Label l) {
                assertFalse(l.throughWalls());
                assertFalse(l.showDistance());
            } else assertFalse(((Shape.Outline) shape).throughWalls());
        }
        return shapes;
    }

    private void hold() {
        held.set(TimiteSignalsTest.item(TIME_GUN));
        for (int i = 0; i < 10; i++) {
            game.kernel().events().post(new BlockUsed(YOUNG_BLOCK, p, now));
            now += 200;
            game.ticks(4);
        }
    }

    private void evolve() {
        game.kernel().events().post(new BlockChanged(YOUNG_BLOCK, TIMITE_BLOCK, p, now));
    }

    @Test
    void gatesAndArrival() {
        area("Dreadfarm");
        assertEquals(0, watches);
        area("Continuum");
        assertEquals(1, watches);
        area("The Mountaintop");
        assertEquals(1, watches);
        assertFalse(values.get(ACTIVE).orElse(false));
        location("mini2B", "hub");
        area("Continuum");
        hold();
        evolve();
        assertEquals(0, watches);
        assertTrue(shapes().isEmpty());
        assertTrue(events.isEmpty());
    }

    @Test
    void cueThenExpiry() {
        area("Continuum");
        hold();
        assertEquals(1, shapes().size());
        assertEquals(true, values.get(EVOLVING).orElseThrow());
        evolve();
        assertEquals("Stop · Timite", ((Shape.Label) shapes().getFirst()).text());
        assertEquals(Map.of("to", "timite", "ms", 2000L, "learned", 2000L), events.getFirst());
        settings.set(COUNTDOWN, false);
        assertTrue(shapes().isEmpty());
        settings.set(COUNTDOWN, true);
        held.clear();
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(EVOLVING).isEmpty());
        now += 24000;
        game.ticks(20);
        assertTrue(shapes().isEmpty());
        now += 1000;
        game.ticks(20);
        assertEquals(2, shapes().size());
        assertEquals(6L, values.get(NEXT_EXPIRY).orElseThrow());
        game.kernel().events().post(new BlockChanged(TIMITE_BLOCK, YOUNG_BLOCK, p, now));
        assertTrue(shapes().isEmpty());
        assertTrue(settings.get(LEARNED).contains("expire=25000,1"));
        settings.set(FORGET, "all");
        assertEquals("", settings.get(LEARNED));
        assertEquals("off", settings.get(FORGET));
    }

    private int mined = 1;

    private void mine(String block, String id, int count) {
        game.kernel().events().post(new BlockBroken(block, new Vec3(++mined, 64, 0), now));
        game.kernel().events().post(new ItemGained(id, id, "", count));
    }

    @Test
    void miningBonusRatesAndTravel() {
        area("Continuum");
        game.prices().motes("TIMITE", 100);
        game.kernel().events().post(new ItemGained("TIMITE", "TIMITE", "", 1));
        assertTrue(events.isEmpty());
        mine(TIMITE_BLOCK, "TIMITE", 1);
        assertEquals(1L, values.get(TIMITE).orElseThrow());
        assertEquals(100L, values.get(MOTES).orElseThrow());
        assertTrue(values.get(MOTES_PER_HOUR).isEmpty());
        assertEquals(Map.of("ore", "timite", "count", 1L, "session", 1L), events.getFirst());
        values.publish(RiftMotes.BONUS).set(10.0);
        now += 21000;
        mine(TIMITE_BLOCK, "TIMITE", 31);
        assertEquals(3510L, values.get(MOTES).orElseThrow());
        assertTrue(values.get(MOTES_PER_HOUR).isPresent());
        mine(YOUNG_BLOCK, "YOUNGITE", 32);
        mine(OBSOLITE_BLOCK, "OBSOLITE", 16);
        assertEquals(32L, values.get(YOUNGITE).orElseThrow());
        assertEquals(16L, values.get(OBSOLITE).orElseThrow());
        assertEquals(Map.of("craftable", 1L), events.getLast());
        assertTrue(values.get(ACTIVE).orElseThrow());
        now += 120000;
        game.ticks(2400);
        assertFalse(values.get(ACTIVE).orElseThrow());
        area("Dreadfarm");
        assertTrue(values.get(TIMITE).isEmpty());
        area("Continuum");
        assertEquals(1L, values.get(HIGHLITE).orElseThrow());
        assertEquals(5, events.size());
    }

    @Test
    void inventoryAndSettingsChangeTargetImmediately() {
        area("Continuum");
        game.kernel().events().post(new InventorySnapshot(Map.of(12, TimiteSignalsTest.item("CHRONO_PICKAXE"))));
        hold();
        evolve();
        assertEquals("1.8s", ((Shape.Label) shapes().getFirst()).text());
        settings.set(TARGET, "timite");
        assertEquals("Stop · Timite", ((Shape.Label) shapes().getFirst()).text());
        settings.set(TARGET, "auto");
        game.kernel().events().post(new InventorySnapshot(Map.of()));
        assertTrue(values.get(AT_TARGET).orElseThrow());
        now += 450;
        game.ticks(2);
        assertTrue(shapes().isEmpty());
    }

    @Test
    void travelAndOffReleaseEverything() {
        area("Continuum");
        hold();
        evolve();
        assertFalse(shapes().isEmpty());
        location("mini2B", "rift");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 m12A"), GameText.of("\u23e3 Continuum"))));
        assertEquals("m12A", values.get(SkyblockValues.SERVER).orElseThrow());
        assertTrue(closed > 0);
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(EVOLVING).isEmpty());
        area("Continuum");
        now += 26000;
        game.ticks(20);
        assertTrue(shapes().isEmpty());
        assertEquals(1, events.size());
        hold();
        assertFalse(shapes().isEmpty());
        settings.set(Setting.toggle("world.rift_timite.enabled", true), false);
        game.kernel().features().refresh();
        assertEquals(0, watches);
        assertTrue(shapes().isEmpty());
        assertTrue(values.get(ACTIVE).isEmpty());
        assertTrue(values.get(EVOLVING).isEmpty());
    }

    /** The server takes the block the player digs, and the client predicts no break. */
    private void serverMined(String block, Vec3 at, String to, long millis) {
        game.session().minedBlocks().digging(at, millis);
        game.session().minedBlocks().changed(block, to, at, millis);
        game.kernel().events().post(new BlockChanged(block, to, at, millis));
    }

    @Test
    void countsWhenOnlyTheServerTakesTheBlock() {
        area("Continuum");
        serverMined(TIMITE_BLOCK, p, "minecraft:air", now);
        game.kernel().events().post(new ItemGained("TIMITE", "TIMITE", "", 3));
        assertEquals(3L, values.get(TIMITE).orElseThrow());
    }

    @Test
    void oresAgedBeforeYouCameAreMarkedWhenYouHoldTheTool() {
        game.services().setVisibleBlocks(new VisibleBlocks() {
            public boolean available() { return true; }
            public List<VisibleBlock> near(Set<String> ids, int radius) {
                assertEquals(AGED, ids);
                return List.of(new VisibleBlock(TIMITE_BLOCK, p, 0, 0));
            }
        });
        area("Continuum");
        game.ticks(20);
        now += 26_000;
        game.ticks(20);
        assertTrue(shapes().isEmpty());
        held.set(new SkyblockItem("EON_PICKAXE", Optional.empty(), "Eon Pickaxe", List.of(), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of()));
        game.ticks(20);
        assertTrue(shapes().isEmpty());
        now += 26_000;
        game.ticks(20);
        assertTrue(shapes().stream().anyMatch(s -> s instanceof Shape.Label l && l.text().equals("<5s")), shapes().toString());
    }

    @Test
    void pausedTrackersCountNothing() {
        area("Continuum");
        game.prices().motes("TIMITE", 100);
        game.kernel().services().get(io.github.maltenn.skyblockultimate.api.track.Trackers.class).setPaused(true);
        mine(TIMITE_BLOCK, "TIMITE", 1);
        assertTrue(values.get(TIMITE).isEmpty());
        assertTrue(values.get(MOTES).isEmpty());
        game.kernel().services().get(io.github.maltenn.skyblockultimate.api.track.Trackers.class).setPaused(false);
        mine(TIMITE_BLOCK, "TIMITE", 2);
        assertEquals(2L, values.get(TIMITE).orElseThrow());
    }
}
