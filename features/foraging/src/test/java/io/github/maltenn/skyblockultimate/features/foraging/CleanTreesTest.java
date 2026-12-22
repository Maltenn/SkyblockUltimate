package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CleanTreesTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("foraging.clean_trees.enabled", true);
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
    void followsLiveModesAndStopsQuietly() {
        visit("foraging_2");
        var first = registry.current();
        assertTrue(first.treeDebris().active());
        assertTrue(first.treeDebris().breaking());
        assertFalse(first.treeDebris().runes());
        assertFalse(values.get(CleanTrees.AVAILABLE).orElseThrow());
        visit("foraging_2");
        assertSame(first, registry.current());
        visit("hub");
        assertEquals(RenderLimits.Limits.NONE, registry.current());
        visit("foraging_3");
        assertTrue(registry.current().treeDebris().active());
        assertTrue(first.treeDebris().ghosts());
        assertTrue(first.treeDebris().trail());
        registry.reportTreeDebris(true, 9, 13);
        assertEquals(0L, values.get(CleanTrees.TRAIL_HIDDEN).orElseThrow());
        harness.ticks(20);
        assertTrue(values.get(CleanTrees.AVAILABLE).orElseThrow());
        assertEquals(9L, values.get(CleanTrees.HIDDEN).orElseThrow());
        assertEquals(13L, values.get(CleanTrees.TRAIL_HIDDEN).orElseThrow());
        settings.set(CleanTrees.AXE_TRAIL, false);
        assertFalse(registry.current().treeDebris().trail());
        assertTrue(registry.current().treeDebris().ghosts());
        settings.set(CleanTrees.GHOST_LOGS, false);
        assertFalse(registry.current().treeDebris().ghosts());
        settings.set(CleanTrees.DEBRIS, false);
        assertFalse(values.get(CleanTrees.ACTIVE).orElseThrow());
        assertTrue(registry.current().none());
        settings.set(CleanTrees.RUNES, true);
        assertTrue(registry.current().treeDebris().runes());
        assertFalse(registry.current().treeDebris().breaking());
        var widgets = harness.hud().widgets();
        enable(false);
        assertEquals(widgets, harness.hud().widgets());
        assertEquals(RenderLimits.Limits.NONE, registry.current());
        assertTrue(values.get(CleanTrees.ACTIVE).isEmpty());
        assertTrue(values.get(CleanTrees.AVAILABLE).isEmpty());
        assertTrue(values.get(CleanTrees.HIDDEN).isEmpty());
        assertTrue(values.get(CleanTrees.TRAIL_HIDDEN).isEmpty());
    }

    private void warp(String mode) {
        harness.warp("mini2A", mode, "Apple", "691d6a3b-23ea-4541-80b5-771facc73b1");
        harness.ticks(20);
    }

    @Test
    void warpReplacesTheRuleWithoutKeepingOldHandles() {
        visit("foraging_2");
        var first = registry.current();
        warp("foraging_1");
        assertEquals(CleanTreesPlan.plan("the_park", false, false, false, true), registry.current().treeDebris());
        assertTrue(values.get(CleanTrees.ACTIVE).orElseThrow());
        settings.set(CleanTrees.AXE_TRAIL, false);
        assertFalse(values.get(CleanTrees.ACTIVE).orElseThrow());
        assertTrue(registry.current().none());
        settings.set(CleanTrees.AXE_TRAIL, true);
        assertTrue(registry.current().treeDebris().trail());
        warp("hub");
        assertTrue(registry.current().none());
        assertTrue(values.get(CleanTrees.TRAIL_HIDDEN).isEmpty());
        warp("foraging_2");
        assertEquals(first, registry.current());
        enable(false);
        assertTrue(registry.current().none());
    }
}
