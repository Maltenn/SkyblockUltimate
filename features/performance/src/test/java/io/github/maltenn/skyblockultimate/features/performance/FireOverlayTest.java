package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Fire;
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

class FireOverlayTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("performance.fire.enabled", false);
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

    private void assertOff() {
        assertEquals(RenderLimits.Limits.NONE, registry.current());
        assertTrue(values.get(FireOverlay.ACTIVE).isEmpty());
        assertTrue(values.get(FireOverlay.AVAILABLE).isEmpty());
        assertTrue(values.get(FireOverlay.BURNING).isEmpty());
    }

    @Test
    void defaultsHealthBurningAndShutdown() {
        assertOff();
        enable(true);
        assertEquals(new Fire(false, 60, 50), registry.current().fire());
        assertTrue(values.get(FireOverlay.ACTIVE).orElseThrow());
        assertFalse(values.get(FireOverlay.AVAILABLE).orElseThrow());
        assertFalse(values.get(FireOverlay.BURNING).orElseThrow());
        var stats = new Stats(0, 0, 0, 0, 0, 60, true);
        registry.report(stats, false, true, true);
        harness.ticks(20);
        assertTrue(values.get(FireOverlay.AVAILABLE).orElseThrow());
        assertTrue(values.get(FireOverlay.BURNING).orElseThrow());
        registry.report(stats, false, false, true);
        harness.ticks(20);
        assertFalse(values.get(FireOverlay.AVAILABLE).orElseThrow());
        assertTrue(values.get(FireOverlay.BURNING).orElseThrow());
        enable(false);
        assertOff();
    }

    @Test
    void eachSettingAppliesImmediately() {
        enable(true);
        settings.set(FireOverlay.LOWER, 0L);
        assertEquals(new Fire(false, 0, 50), registry.current().fire());
        settings.set(FireOverlay.OPACITY, 100L);
        assertTrue(registry.current().none());
        assertFalse(values.get(FireOverlay.ACTIVE).orElseThrow());
        settings.set(FireOverlay.HIDE, true);
        assertEquals(new Fire(true, 0, 100), registry.current().fire());
        assertTrue(values.get(FireOverlay.ACTIVE).orElseThrow());
        settings.set(FireOverlay.HIDE, false);
        settings.set(FireOverlay.OPACITY, 0L);
        assertEquals(new Fire(false, 0, 0), registry.current().fire());
    }

    @Test
    void fieryUsesLiveModesAndEverywhereIncludesUnknownIslands() {
        enable(true);
        settings.set(FireOverlay.WHERE, "fiery");
        assertTrue(registry.current().none());
        for (String mode : List.of("crimson_isle", "kuudra", "dynamic", "hub", "unknown", "")) {
            visit(mode);
            boolean fiery = mode.equals("crimson_isle") || mode.equals("kuudra");
            assertEquals(fiery, registry.current().fire().active(), mode);
            assertEquals(fiery, values.get(FireOverlay.ACTIVE).orElseThrow(), mode);
            settings.set(FireOverlay.WHERE, "everywhere");
            assertTrue(registry.current().fire().active(), mode);
            settings.set(FireOverlay.WHERE, "fiery");
        }
    }
}
