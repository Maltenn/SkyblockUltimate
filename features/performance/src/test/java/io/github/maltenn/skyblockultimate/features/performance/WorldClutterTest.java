package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Clutter;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Stats;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.render.RenderLimitRegistry;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorldClutterTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("performance.clutter.enabled", false);
    private ReplayHarness harness;
    private RenderLimitRegistry registry;
    private Settings settings;
    private Values values;

    @BeforeEach
    void start(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        visit("hub");
        var services = harness.kernel().services();
        registry = (RenderLimitRegistry) services.get(RenderLimits.class);
        settings = services.get(Settings.class);
        values = services.get(Values.class);
    }

    private void visit(String island) {
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
        harness.ticks(20);
    }

    private void enable(boolean on) {
        settings.set(ENABLED, on);
        harness.kernel().features().refresh();
    }

    @AfterEach
    void noFailures() {
        assertTrue(harness.alerts().isEmpty());
        assertTrue(harness.links().offers().isEmpty());
        assertTrue(harness.links().confirmations().isEmpty());
        assertTrue(harness.errors().isEmpty(), harness.errors().toString());
    }


    @Test
    void defaultsHealthCountersAndShutdown() {
        assertTrue(registry.current().none());
        assertTrue(values.get(WorldClutter.ACTIVE).isEmpty());
        enable(true);
        assertEquals(new Clutter(false, true, true, true), registry.current().clutter());
        assertTrue(values.get(WorldClutter.ACTIVE).orElseThrow());
        assertFalse(values.get(WorldClutter.AVAILABLE).orElseThrow());
        assertEquals(0L, values.get(WorldClutter.HIDDEN).orElseThrow());
        var stats = new Stats(0, 0, 0, 0, 0, 0, true, 0, 0, 0, true, 13, 42);
        registry.report(stats, false);
        harness.ticks(20);
        assertTrue(values.get(WorldClutter.AVAILABLE).orElseThrow());
        assertFalse(values.get(WorldClutter.FLASH_AVAILABLE).orElseThrow());
        assertEquals(42L, values.get(WorldClutter.HIDDEN).orElseThrow());
        registry.report(stats, true);
        harness.ticks(20);
        assertTrue(values.get(WorldClutter.FLASH_AVAILABLE).orElseThrow());
        enable(false);
        assertEquals(RenderLimits.Limits.NONE, registry.current());
        assertTrue(values.get(WorldClutter.ACTIVE).isEmpty());
        assertTrue(values.get(WorldClutter.HIDDEN).isEmpty());
    }

    @Test
    void eachSwitchAppliesAtOnce() {
        enable(true);
        settings.set(WorldClutter.LIGHTNING, false);
        assertEquals(new Clutter(false, false, true, true), registry.current().clutter());
        settings.set(WorldClutter.XP_ORBS, false);
        assertEquals(new Clutter(false, false, true, false), registry.current().clutter());
        settings.set(WorldClutter.SKY_FLASH, false);
        assertTrue(registry.current().none());
        assertFalse(values.get(WorldClutter.ACTIVE).orElseThrow());
        settings.set(WorldClutter.FALLING_BLOCKS, true);
        assertEquals(new Clutter(true, false, false, false), registry.current().clutter());
        settings.set(WorldClutter.LIGHTNING, true);
        assertEquals(new Clutter(true, true, false, false), registry.current().clutter());
    }

    @Test
    void liveIslandModes() {
        enable(true);
        settings.set(WorldClutter.WHERE, "busy");
        assertTrue(registry.current().clutter().active());
        visit("dynamic");
        assertTrue(registry.current().none());
        settings.set(WorldClutter.WHERE, "everywhere");
        assertTrue(registry.current().clutter().active());
        settings.set(WorldClutter.WHERE, "busy");
        visit("mining_3");
        assertTrue(registry.current().clutter().active());
        settings.set(WorldClutter.WHERE, "everywhere");
        visit("unknown");
        assertTrue(registry.current().none());
    }

    @Test
    void keepsBossSignalsOnlyWhereNeeded() {
        enable(true);
        settings.set(WorldClutter.FALLING_BLOCKS, true);
        for (String mode : List.of("dungeon", "kuudra", "kuudras_hollow")) {
            visit(mode);
            assertEquals(new Clutter(false, false, true, true), registry.current().clutter());
            settings.set(WorldClutter.DUNGEONS, true);
            assertEquals(new Clutter(true, true, true, true), registry.current().clutter());
            settings.set(WorldClutter.DUNGEONS, false);
        }
        visit("garden");
        assertEquals(new Clutter(true, true, true, true), registry.current().clutter());
    }
}
