package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.features.garden.BlocksPerSecond.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import io.github.maltenn.skyblockultimate.api.world.BlockChanged;
import io.github.maltenn.skyblockultimate.api.world.BlockChanges;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BlocksPerSecondTest {
    private Instant now = Instant.EPOCH;
    private ReplayHarness replay;
    private Values values;
    private Settings settings;
    private final List<Map<String, Object>> ends = new ArrayList<>();
    private final List<Map<String, Object>> records = new ArrayList<>();
    private final List<Map<String, Object>> lows = new ArrayList<>();
    private final List<Map<String, Object>> missing = new ArrayList<>();
    private int x;

    @BeforeEach
    void start(@TempDir Path folder) {
        replay = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        replay.accept(new Facts.HypixelHello("PRODUCTION"));
        island("garden");
        values = replay.kernel().services().get(Values.class);
        settings = replay.kernel().services().get(Settings.class);
        var triggers = replay.services().triggers();
        triggers.listen(Id.of("garden.bps_run_end"), ends::add);
        triggers.listen(Id.of("garden.bps_best"), records::add);
        triggers.listen(Id.of("garden.bps_low"), lows::add);
        triggers.listen(Id.of("garden.bps_no_signal"), missing::add);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), replay.errors());
    }

    private void island(String name) {
        replay.accept(new Facts.Location("mini1A", "SKYBLOCK", null, name, null));
    }

    private void profile(int n) {
        replay.accept(new Facts.Chat(GameText.of("Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b1" + n), false));
    }

    private void hit(String block) {
        replay.kernel().events().post(new BlockBroken("minecraft:" + block, new Vec3(x++, 70, 0), now.toEpochMilli()));
    }

    private void lane(int count, int step) {
        for (int i = 0; i < count; i++) {
            now = now.plusMillis(step);
            hit("melon");
        }
    }

    private void idle(int seconds) {
        now = now.plusSeconds(seconds);
        replay.ticks(10);
    }

    private String card() {
        return content(values).toString();
    }

    @Test
    void laneAndTail() {
        settings.set(RUN_GAP, 2L);
        hit("short_grass");
        assertTrue(values.get(BLOCKS_RUN).isEmpty());
        lane(201, 50);
        x--;
        hit("melon");
        assertEquals(1L, values.get(GHOSTS).orElseThrow());
        assertEquals(201L, values.get(BLOCKS_SESSION).orElseThrow());
        assertEquals("Melon", values.get(CROP).orElseThrow());
        assertEquals("melon_slice", values.get(CROP_ICON).orElseThrow());
        assertEquals(20.0, values.get(BPS).orElseThrow());
        assertEquals(20.0, values.get(RUN).orElseThrow());
        assertEquals(20.0, values.get(PEAK).orElseThrow());
        assertEquals(100L, values.get(CAP_PERCENT).orElseThrow());
        assertTrue(card().contains(Ui.meter(1f, Tone.SUCCESS).toString()));
        idle(1);
        hit("oak_leaves");
        idle(1);
        assertEquals(12.0, values.get(BPS).orElseThrow());
        idle(3);
        assertTrue(values.get(BPS).isEmpty());
        assertTrue(values.get(RUN).isEmpty());
        assertEquals("idle", values.get(STATE).orElseThrow());
        assertEquals(List.of(Map.of("crop", "Melon", "blocks", 201L, "seconds", 10L,
                "bps", 20.0, "peak", 20.0)), ends);
    }

    @Test
    void recordsFollowProfileAndOnlyRewardLongPureRuns() {
        profile(1);
        lane(301, 100);
        idle(5);
        for (int i = 0; i <= 600; i++) {
            now = now.plusMillis(100);
            hit(i % 5 == 0 ? "pumpkin" : "melon");
        }
        idle(5);
        assertTrue(records.isEmpty());
        lane(601, 100);
        idle(5);
        assertEquals(List.of(Map.of("crop", "Melon", "bps", 10.0, "previous", 0.0)), records);
        assertTrue(card().contains("New best"));
        idle(10);
        assertTrue(values.get(NEW_BEST).isEmpty());
        island("hub");
        assertTrue(values.get(STATE).isEmpty());
        island("garden");
        assertEquals("Melon: 10.0", values.get(BESTS).orElseThrow());
        hit("melon");
        assertEquals(10.0, values.get(BEST).orElseThrow());
        profile(2);
        assertTrue(values.get(BLOCKS_RUN).isEmpty());
        assertTrue(values.get(BESTS).isEmpty());
        profile(1);
        assertEquals("Melon: 10.0", values.get(BESTS).orElseThrow());
    }

    @Test
    void toleratesDamagedLabelsAndSortsTheRest() {
        var tracker = replay.services().trackers().tracker(Id.of("garden.bps"));
        tracker.setLabel("best_wheat", "18.44");
        tracker.setLabel("best_melon", "bad");
        tracker.setLabel("best_cactus", "NaN");
        tracker.setLabel("best_sugar_cane", "19.1");
        island("hub");
        island("garden");
        assertEquals("Sugar Cane: 19.1\nWheat: 18.4", values.get(BESTS).orElseThrow());
    }

    @Test
    void alertOnlyWhileBreaking() {
        settings.set(LOW_ALERT, 15L);
        settings.set(LOW_TITLE, true);
        lane(400, 100);
        assertEquals(1, lows.size());
        assertTrue(card().contains(Ui.meter(.5f, Tone.WARNING).toString()));
        assertTrue(card().contains("Missed"));
        assertTrue(replay.alerts().contains("title Slow: 10.0 blocks per second"));
        lane(1, 100);
        assertEquals(2, lows.size());
        idle(35);
        assertEquals(2, lows.size());
    }

    @Test
    void counterAndSilence() {
        var held = values.publish(SkyblockValues.HELD_ITEM);
        held.set(ToolCheckTest.tool("MELON_DICER", 1000));
        lane(100, 50);
        held.set(ToolCheckTest.tool("MELON_DICER", 1312));
        assertEquals(3.12, values.get(DROPS).orElseThrow());
        assertTrue(card().contains("Drops per block"));
        idle(9);
        assertTrue(missing.isEmpty());
        idle(1);
        assertEquals("no_signal", values.get(STATE).orElseThrow());
        assertTrue(values.get(BPS).isEmpty());
        assertTrue(card().contains("Your block breaks are not seen"));
        hit("melon");
        assertEquals("ok", values.get(STATE).orElseThrow());
        idle(10);
        assertEquals(1, missing.size());
    }

    @Test
    void cactus() {
        var held = values.publish(SkyblockValues.HELD_ITEM);
        held.set(ToolCheckTest.tool("CACTUS_KNIFE", 1000));
        idle(1);
        held.set(ToolCheckTest.tool("CACTUS_KNIFE", 1100));
        assertTrue(card().contains("Cactus breaks not seen yet"));
        assertEquals(List.of(Map.of("crop", "Cactus")), missing);
    }

    @Test
    void impossibleSpeedAndContextChanges() {
        replay.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/16/26 m1A"))));
        lane(22, 40);
        assertEquals("suspect", values.get(STATE).orElseThrow());
        assertTrue(card().contains("Blocks may count twice"));
        replay.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/16/26 m2A"))));
        assertTrue(values.get(BLOCKS_RUN).isEmpty());
        lane(42, 60);
        assertTrue(card().contains(Ui.meter(.83f, Tone.ACCENT).toString()));
        island("hub");
        assertTrue(values.get(BPS).isEmpty());
    }

    @Test
    void previewRows() {
        String preview = content(widget().previewReader()).toString();
        for (String label : List.of("Wheat", "19.4 blocks/s", "19.1/s · peak 19.8/s", "38 blocks in 40s", "3.12", "Best run", "19.6/s")) {
            assertTrue(preview.contains(label), label);
        }
    }

    private void gone(String from, String to, int x, int y) {
        replay.kernel().events().post(new BlockChanged(from, to, new Vec3(x, y, 0), now.toEpochMilli()));
    }

    @Test
    void cactusKnifeCountsWhatTheServerTakesAway() {
        var watched = new ArrayList<Set<String>>();
        replay.services().setBlockChanges(new BlockChanges() {
            public Subscription watch(Set<String> ids) {
                watched.add(ids);
                return () -> watched.remove(ids);
            }
            public boolean available() { return true; }
        });
        replay.services().setPlayerPosition(new PlayerPosition() {
            public boolean available() { return true; }
            public Optional<Vec3> feet() { return Optional.of(new Vec3(x, 70, 0)); }
        });
        var held = values.publish(SkyblockValues.HELD_ITEM);
        held.set(ToolCheckTest.tool("MELON_DICER", 1));
        assertTrue(watched.isEmpty());
        gone("minecraft:cactus", "minecraft:air", x, 71);
        assertTrue(values.get(BLOCKS_RUN).isEmpty());
        held.set(ToolCheckTest.tool("CACTUS_KNIFE_2", 1000));
        held.set(ToolCheckTest.tool("CACTUS_KNIFE_2", 1100));
        assertEquals(List.of(Set.of("minecraft:cactus")), watched);
        idle(1);
        held.set(ToolCheckTest.tool("CACTUS_KNIFE_2", 1200));
        assertFalse(card().contains("not seen yet"));
        assertTrue(missing.isEmpty());
        for (int i = 0; i < 100; i++) {
            now = now.plusMillis(100);
            x++;
            gone("minecraft:cactus", "minecraft:air", x, 71);
            gone("minecraft:cactus", "minecraft:air", x, 72);
        }
        gone("minecraft:cactus", "minecraft:air", x + 20, 71); // someone else's
        gone("minecraft:air", "minecraft:cactus", x, 71);
        assertEquals("Cactus", values.get(CROP).orElseThrow());
        assertEquals(100L, values.get(BLOCKS_RUN).orElseThrow());
        assertEquals(10.0, values.get(RUN).orElseThrow());
        assertEquals("ok", values.get(STATE).orElseThrow());
        held.set(ToolCheckTest.tool("MELON_DICER", 1));
        assertTrue(watched.isEmpty());
        held.set(ToolCheckTest.tool("CACTUS_KNIFE", 1));
        island("hub");
        assertTrue(watched.isEmpty());
    }
}
