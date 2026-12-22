package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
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

class NightVisionTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("performance.night_vision.enabled", false);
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
        assertTrue(values.get(NightVision.ACTIVE).isEmpty());
        assertTrue(values.get(NightVision.AVAILABLE).isEmpty());
        assertTrue(values.get(NightVision.SHOWN).isEmpty());
    }

    @Test
    void defaultsAndLiveIslandModes() {
        assertOff();
        enable(true);
        assertEquals(new RenderLimits.NightVision(60, "smooth", 3), registry.current().nightVision());
        for (String mode : List.of("mining_2", "dungeon", "crystal_hollows", "mineshaft")) {
            visit(mode);
            assertEquals(new RenderLimits.NightVision(100, "smooth", 3), registry.current().nightVision(), mode);
            assertTrue(values.get(NightVision.ACTIVE).orElseThrow());
        }
        settings.set(NightVision.DARK_ISLANDS, "");
        assertEquals(60, registry.current().nightVision().strength());
        settings.set(NightVision.DARK_ISLANDS, " , MINESHAFT , hub, ");
        settings.set(NightVision.DARK_STRENGTH, 72L);
        assertEquals(72, registry.current().nightVision().strength());
    }

    @Test
    void immediateSettingsAndVanillaOptOut() {
        enable(true);
        settings.set(NightVision.STRENGTH, 0L);
        assertEquals(0, registry.current().nightVision().strength());
        settings.set(NightVision.FADE_SECONDS, 8L);
        assertEquals(8, registry.current().nightVision().fadeSeconds());
        settings.set(NightVision.FADE, "hold");
        assertEquals("hold", registry.current().nightVision().fade());
        settings.set(NightVision.STRENGTH, 100L);
        settings.set(NightVision.FADE, "vanilla");
        assertEquals(RenderLimits.Limits.NONE, registry.current());
        assertFalse(values.get(NightVision.ACTIVE).orElseThrow());
    }

    @Test
    void publishesZeroAndWithdrawsAbsentStrength() {
        enable(true);
        assertTrue(values.get(NightVision.SHOWN).isEmpty());
        registry.reportNightVision(true, 42);
        harness.ticks(20);
        assertTrue(values.get(NightVision.AVAILABLE).orElseThrow());
        assertEquals(42L, values.get(NightVision.SHOWN).orElseThrow());
        registry.reportNightVision(true, 0);
        harness.ticks(20);
        assertEquals(0L, values.get(NightVision.SHOWN).orElseThrow());
        registry.reportNightVision(false, -1);
        harness.ticks(20);
        assertTrue(values.get(NightVision.SHOWN).isEmpty());
        assertFalse(values.get(NightVision.AVAILABLE).orElseThrow());
        registry.reportNightVision(true, 60);
        harness.ticks(20);
        enable(false);
        assertOff();
    }

    @Test
    void updatesHandleOnlyWhenSelectionChanges() {
        class CountingRender implements RenderLimits, RenderLimits.Handle {
            int sets;
            Limits current = Limits.NONE;
            public Limits current() { return current; }
            public Handle apply(Limits limits) { current = limits; return this; }
            public void set(Limits limits) { current = limits; sets++; }
            public void close() { current = Limits.NONE; }
        }
        var fake = new CountingRender();
        var enabled = new java.util.concurrent.atomic.AtomicBoolean();
        var game = new ReplayHarness(feature -> enabled.get() && feature.id().value().equals("performance.night_vision"),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.kernel().services().register(RenderLimits.class, fake);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        enabled.set(true);
        for (String mode : List.of("hub", "mineshaft", "crystal_hollows", "dungeon")) {
            game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
            game.ticks(20);
        }
        game.kernel().settings().set(NightVision.STRENGTH, 20L);
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertEquals(2, fake.sets);
    }
}
