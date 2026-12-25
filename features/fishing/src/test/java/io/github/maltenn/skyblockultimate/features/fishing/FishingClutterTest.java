package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FishingClutterTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("fishing.clutter.enabled", false);
    private Instant now = Instant.EPOCH;
    private ReplayHarness replay;
    private Settings settings;
    private Values values;
    private RenderLimits limits;

    @BeforeEach
    void start(@TempDir Path folder) {
        replay = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().getFirst());
        replay.accept(new Facts.HypixelHello("PRODUCTION"));
        replay.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        values = replay.kernel().services().get(Values.class);
        settings = replay.kernel().services().get(Settings.class);
        limits = replay.services().renderLimits();
        assertFalse(settings.get(ENABLED));
        settings.set(ENABLED, true);
        replay.kernel().features().refresh();
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), replay.errors());
    }

    @Test
    void lingerStartsWhenBothSignalsEnd() {
        var bobber = values.publish(SkyblockValues.BOBBER_TENTHS);
        assertTrue(limits.current().none());
        assertFalse(values.get(FishingClutter.ACTIVE).orElseThrow());
        bobber.set(0L);
        assertTrue(limits.current().hideOtherBobbers());
        assertTrue(values.get(FishingClutter.ACTIVE).orElseThrow());
        bobber.clear();
        now = now.plusSeconds(21);
        replay.ticks(100);
        assertTrue(limits.current().hideChum());
        now = now.plus(FishingTracker.IDLE);
        replay.ticks(100);
        assertFalse(values.get(FishingTracker.ACTIVE).orElseThrow());
        now = now.plusSeconds(19);
        replay.ticks(1);
        assertTrue(limits.current().hideChum());
        now = now.plusSeconds(1);
        replay.ticks(1);
        assertTrue(limits.current().none());
        assertFalse(values.get(FishingClutter.ACTIVE).orElseThrow());
    }

    @Test
    void bobberAloneAndZeroLinger() {
        settings.set(Setting.toggle("fishing.tracker.enabled", true), false);
        replay.kernel().features().refresh();
        replay.ticks(1);
        var bobber = values.publish(SkyblockValues.BOBBER_TENTHS);
        bobber.set(1L);
        assertTrue(limits.current().hideChum());
        bobber.clear();
        assertTrue(limits.current().hideChum());
        settings.set(FishingClutter.LINGER_SECONDS, 0L);
        assertTrue(limits.current().hideChum(), "between two casts you still fish, as with the panel on");
        now = now.plus(FishingTracker.IDLE);
        replay.ticks(100);
        assertTrue(limits.current().none());
    }

    @Test
    void alwaysAndLiveSwitchesComposeWithMarker() {
        settings.set(FishingClutter.WHEN, "always");
        assertTrue(limits.current().hideOtherBobbers());
        settings.set(BiteAlert.HIDE_MARKER, true);
        settings.set(FishingClutter.OTHER_BOBBERS, false);
        assertFalse(limits.current().hideOtherBobbers());
        assertTrue(limits.current().hideChum());
        assertTrue(limits.current().hideBiteMarker());
        settings.set(ENABLED, false);
        replay.kernel().features().refresh();
        assertFalse(limits.current().hideChum());
        assertTrue(limits.current().hideBiteMarker());
        settings.set(BiteAlert.HIDE_MARKER, false);
        assertTrue(limits.current().none());
    }
}
