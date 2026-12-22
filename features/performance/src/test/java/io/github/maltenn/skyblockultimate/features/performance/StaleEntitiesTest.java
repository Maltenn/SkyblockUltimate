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

class StaleEntitiesTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("performance.stale.enabled", false);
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
        assertTrue(values.get(StaleEntities.ACTIVE).isEmpty());
        assertTrue(values.get(StaleEntities.AVAILABLE).isEmpty());
        assertTrue(values.get(StaleEntities.HIDDEN).isEmpty());
        assertTrue(values.get(StaleEntities.NOW).isEmpty());
    }

    @Test
    void defaultsSettingsAndShutdown() {
        assertOff();
        enable(true);
        assertEquals(new RenderLimits.Stale(true, true, true, 40), registry.current().stale());
        assertTrue(values.get(StaleEntities.ACTIVE).orElseThrow());
        settings.set(StaleEntities.GRACE, 5L);
        assertEquals(100, registry.current().stale().graceTicks());
        settings.set(StaleEntities.TAGS, false);
        assertEquals(new RenderLimits.Stale(false, true, true, 100), registry.current().stale());
        settings.set(StaleEntities.MODELS, false);
        assertEquals(new RenderLimits.Stale(false, false, true, 100), registry.current().stale());
        settings.set(StaleEntities.FLASH_STANDS, false);
        assertEquals(RenderLimits.Limits.NONE, registry.current());
        assertFalse(values.get(StaleEntities.ACTIVE).orElseThrow());
        settings.set(StaleEntities.TAGS, true);
        registry.reportStale(true, 7, 1);
        harness.ticks(20);
        assertEquals(1L, values.get(StaleEntities.NOW).orElseThrow());
        enable(false);
        assertOff();
    }

    @Test
    void statusAndIslandChangesAreQuiet() {
        enable(true);
        assertFalse(values.get(StaleEntities.AVAILABLE).orElseThrow());
        assertEquals(0L, values.get(StaleEntities.HIDDEN).orElseThrow());
        assertTrue(values.get(StaleEntities.NOW).isEmpty());
        registry.reportStale(true, 300, 2);
        harness.ticks(20);
        assertTrue(values.get(StaleEntities.AVAILABLE).orElseThrow());
        assertEquals(300L, values.get(StaleEntities.HIDDEN).orElseThrow());
        assertEquals(2L, values.get(StaleEntities.NOW).orElseThrow());
        var changes = new java.util.ArrayList<String>();
        values.observe(StaleEntities.ACTIVE, ignored -> changes.add("active"));
        values.observe(StaleEntities.AVAILABLE, ignored -> changes.add("available"));
        values.observe(StaleEntities.HIDDEN, ignored -> changes.add("hidden"));
        values.observe(StaleEntities.NOW, ignored -> changes.add("now"));
        visit("dynamic");
        visit("hub");
        assertTrue(changes.isEmpty(), changes.toString());
        registry.reportStale(true, 300, 0);
        harness.ticks(20);
        assertTrue(values.get(StaleEntities.NOW).isEmpty());
        assertEquals(List.of("now"), changes);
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
        var game = new ReplayHarness(feature -> enabled.get() && feature.id().value().equals("performance.stale"),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.kernel().services().register(RenderLimits.class, fake);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        enabled.set(true);
        for (String mode : List.of("hub", "dynamic", "hub")) {
            game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
            game.ticks(20);
        }
        assertEquals(1, fake.sets);
        game.kernel().settings().set(StaleEntities.GRACE, 5L);
        game.kernel().settings().set(StaleEntities.GRACE, 5L);
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertEquals(2, fake.sets);
    }
}
