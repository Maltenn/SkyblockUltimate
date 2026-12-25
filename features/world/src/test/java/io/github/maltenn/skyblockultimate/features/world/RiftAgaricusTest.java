package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.RiftAgaricus.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.testkit.SafeMarks;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class RiftAgaricusTest {
    private static final String BROWN = "minecraft:brown_mushroom";
    private static final String RED = "minecraft:red_mushroom";
    private static final String AIR = "minecraft:air";
    private long now = 10000;
    private int watches;
    private TargetBlock target;
    private ReplayHarness game;
    private Values values;
    private ValuePublisher<SkyblockItem> held;
    private Tracker tracker;

    @BeforeEach
    void start(@TempDir Path dir) {
        game = ReplayHarness.withServices(dir, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(p(0)); }
            public boolean targetAvailable() { return true; }
            public Optional<TargetBlock> target() { return Optional.ofNullable(target); }
        });
        game.services().setBlockChanges(new BlockChanges() {
            public boolean available() { return true; }
            public Subscription watch(Set<String> ids) {
                if (!ids.contains(BROWN)) return () -> {};
                assertTrue(ids.contains(RED));
                watches++;
                return () -> watches--;
            }
        });
        values = game.kernel().services().get(Values.class);
        held = values.publish(SkyblockValues.HELD_ITEM);
        tracker = game.services().trackers().tracker(Id.of("world.rift_agaricus"));
        warp("rift", 1);
    }

    @AfterEach
    void healthy() { assertEquals(List.of(), game.errors()); }

    private void warp(String mode, int profile) {
        target = null;
        game.warp("mini1A", mode, profile == 1 ? "Apple" : "Banana",
                "00000000-0000-0000-0000-00000000000" + profile);
        area("Dreadfarm");
        wand();
    }

    private void area(String name) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("\u23e3 " + name))));
    }

    private void wand() {
        held.set(new SkyblockItem("FARMING_WAND", Optional.empty(), "", List.of(), 1,
                Optional.empty(), "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(),
                Optional.empty(), Map.of()));
    }

    private Vec3 p(int x) { return new Vec3(x, 70, 0); }

    private void look(int x, String block) {
        target = new TargetBlock(block, p(x));
        game.ticks(1);
    }

    private void change(int x, String from, String to) {
        game.kernel().events().post(new BlockChanged(from, to, p(x), now));
    }

    private List<String> labels() {
        return game.services().worldShapes().shapes().stream().map(shape -> {
            var label = assertInstanceOf(Shape.Label.class, shape);
            assertFalse(label.throughWalls());
            return label.text();
        }).toList();
    }

    private void sample(long ms) {
        change(1, AIR, BROWN);
        look(1, BROWN);
        target = null;
        now += ms;
        change(1, BROWN, RED);
        change(1, RED, AIR);
    }

    @Test
    void underCrosshairAndAwayOnlyOnePingPerTransition() {
        look(3, RED);
        assertTrue(labels().isEmpty());
        look(1, BROWN);
        now += 2000;
        look(1, BROWN);
        assertEquals(List.of("0:02 elapsed"), labels());
        look(1, RED);
        assertEquals(List.of("Harvest"), labels());
        SafeMarks.check(game, 0x55FF55, Tone.SUCCESS);
        assertTrue(game.alerts().isEmpty());
        game.kernel().settings().set(PING, true);
        look(2, BROWN);
        target = null;
        change(2, BROWN, RED);
        change(2, BROWN, RED);
        change(3, BROWN, RED);
        assertEquals(2L, values.get(READY).orElseThrow());
        assertEquals(List.of("sound PING"), game.alerts());
        change(1, RED, BROWN);
        assertEquals(List.of("Harvest"), labels());
        change(2, RED, AIR);
        assertTrue(labels().isEmpty());
        assertTrue(values.get(READY).isEmpty());
    }

    @Test
    void swapAllowsBriefFinishButNoNewTargets() {
        look(1, BROWN);
        held.clear();
        now += 2000;
        look(2, BROWN);
        change(1, BROWN, RED);
        assertEquals(List.of("Harvest"), labels());
        now += 1000;
        game.ticks(1);
        assertTrue(labels().isEmpty());
        assertEquals(0, watches);
        wand();
        look(1, RED);
        assertTrue(labels().isEmpty());
    }

    @Test
    void serverChangeAtGraceBoundaryCannotPingBeforeNextTick() {
        game.kernel().settings().set(PING, true);
        look(1, BROWN);
        held.clear();
        now += 3000;
        change(1, BROWN, RED);
        assertTrue(game.alerts().isEmpty());
        assertTrue(labels().isEmpty());
        assertEquals(0, watches);
    }

    @Test
    void thirteenthEvictsOldestAndUnseenNeverShows() {
        for (int i = 1; i <= 12; i++) look(i, BROWN);
        assertEquals(12, labels().size());
        look(13, BROWN);
        change(1, BROWN, RED);
        change(14, AIR, BROWN);
        change(14, BROWN, RED);
        assertEquals(12, labels().size());
        assertEquals(0L, values.get(READY).orElseThrow());
        change(13, BROWN, RED);
        assertEquals(1L, values.get(READY).orElseThrow());
        assertTrue(tracker.label("growth_ms").isEmpty());
    }

    @Test
    void learnsOnlyCompleteCyclesAndNeverPredictsRed() {
        sample(3000);
        sample(5000);
        look(1, BROWN);
        assertEquals(List.of("0:00 elapsed"), labels());
        now += 500;
        change(1, BROWN, RED);
        change(1, RED, AIR);
        assertEquals("3000,5000", tracker.label("growth_ms").orElseThrow());
        sample(4000);
        look(2, BROWN);
        assertEquals(4L, values.get(NEXT).orElseThrow());
        now += 1000;
        look(3, BROWN);
        assertEquals(List.of("0:03 left", "0:04 left"), labels());
        assertEquals(3L, values.get(NEXT).orElseThrow());
        target = null;
        now += 4000;
        game.ticks(1);
        assertTrue(values.get(NEXT).isEmpty());
        assertEquals(0L, values.get(READY).orElseThrow());
        assertFalse(labels().contains("Harvest"));
    }

    @Test
    void rollingMedianSurvivesWarpButMarksAndOldAlertsDoNot() {
        sample(9000);
        for (int i = 0; i < 8; i++) sample(3000);
        sample(80000);
        assertEquals("3000,".repeat(8) + "80000", tracker.label("growth_ms").orElseThrow());
        look(1, BROWN);
        game.kernel().settings().set(PING, true);
        warp("rift", 1);
        look(1, RED);
        assertTrue(game.alerts().isEmpty());
        assertTrue(labels().isEmpty());
        look(2, BROWN);
        assertEquals(List.of("0:03 left"), labels());
        warp("rift", 2);
        look(2, BROWN);
        assertTrue(values.get(NEXT).isEmpty());
    }

    @Test
    void damagedSaveFallsBackToElapsed() {
        tracker.setLabel("growth_ms", "1000,2000,bad,3000");
        warp("rift", 1);
        look(2, BROWN);
        assertEquals(List.of("0:00 elapsed"), labels());
    }

    @Test
    void scopedToBothRiftModesAndBothAreas() {
        assertEquals(1, watches);
        area("West Village");
        look(1, BROWN);
        assertEquals(1, labels().size());
        area("Wyld Woods");
        look(2, BROWN);
        assertEquals(0, watches);
        assertTrue(labels().isEmpty());
        warp("hub", 1);
        look(1, BROWN);
        assertTrue(labels().isEmpty());
        warp("the_rift", 1);
        look(1, BROWN);
        assertEquals(1, labels().size());
    }
}
