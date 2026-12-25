package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.features.garden.SteadyCrops.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.SteadyBlocks.Rule;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SteadyCropsTest {
    @Test
    void followsSettingsHealthAndWarps(@TempDir Path folder) {
        var garden = new GeneratedModule().modules().iterator().next();
        var only = garden.features().stream().filter(f -> f.id().equals(Id.of("garden.steady_crops"))).toList();
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new ModuleDescriptor(garden.id(), garden.dependsOn(), only));
        var blocks = game.services().steadyBlocks();
        var settings = game.kernel().settings();
        var values = game.kernel().services().get(Values.class);
        var enabled = Setting.toggle("garden.steady_crops.enabled", false);
        var location = new Facts.Location("mini1A", "SKYBLOCK", null, "garden", null);
        game.accept(new Facts.HypixelHello("PRODUCTION")).accept(location).ticks(1);
        assertSame(Rule.NONE, blocks.current());
        assertEquals(0, blocks.handles());
        settings.set(enabled, true);
        game.kernel().features().refresh();
        game.ticks(1);
        var both = SteadyCropPlan.rule("garden", true, true);
        assertEquals(both, blocks.current());
        assertTrue(values.get(ACTIVE).orElseThrow());
        assertFalse(values.get(AVAILABLE).orElseThrow());
        long version = blocks.version();
        blocks.report(true);
        game.accept(location).ticks(20);
        assertTrue(values.get(AVAILABLE).orElseThrow());
        assertEquals(version, blocks.version());
        settings.set(CENTER, false);
        assertEquals(SteadyCropPlan.rule("garden", false, true), blocks.current());
        settings.set(VARIANTS, false);
        assertEquals(Rule.NONE, blocks.current());
        assertFalse(values.get(ACTIVE).orElseThrow());
        settings.set(CENTER, true);
        settings.set(VARIANTS, true);
        game.warp("mini2B", "hub", "Apple", "abc").ticks(2);
        assertSame(Rule.NONE, blocks.current());
        assertEquals(0, blocks.handles());
        settings.set(EVERYWHERE, true);
        assertEquals(both, blocks.current());
        settings.set(EVERYWHERE, false);
        assertSame(Rule.NONE, blocks.current());
        game.warp("mini3C", "garden", "Apple", "abc").ticks(2);
        assertEquals(both, blocks.current());
        assertEquals(1, blocks.handles());
        settings.set(enabled, false);
        game.kernel().features().refresh();
        assertSame(Rule.NONE, blocks.current());
        assertEquals(0, blocks.handles());
        assertTrue(values.get(ACTIVE).isEmpty());
        assertTrue(values.get(AVAILABLE).isEmpty());
        assertEquals(List.of(), game.alerts());
        assertEquals(List.of(), game.errors());
    }

    @Test
    void choicesMadeElsewhereWaitForTheGarden(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        var blocks = game.services().steadyBlocks();
        var settings = game.kernel().settings();
        var values = game.kernel().services().get(Values.class);
        settings.set(Setting.toggle("garden.steady_crops.enabled", false), true);
        game.kernel().features().refresh();
        for (String island : List.of("dynamic", "hub", "farming_1")) {
            game.warp("mini1A", island, "Apple", "abc");
            settings.set(CENTER, false);
            settings.set(CENTER, true);
            assertSame(Rule.NONE, blocks.current(), island);
            assertFalse(values.get(ACTIVE).orElse(false), island);
            assertEquals(0, blocks.handles(), island);
        }
        settings.set(VARIANTS, false);
        game.warp("mini2B", "garden", "Apple", "abc");
        assertEquals(SteadyCropPlan.rule("garden", true, false), blocks.current());
        // Another Garden server restarts the feature: still one rule, and the same one.
        game.warp("mini3C", "garden", "Apple", "abc");
        assertEquals(SteadyCropPlan.rule("garden", true, false), blocks.current());
        assertEquals(1, blocks.handles());
        assertEquals(List.of(), game.errors());
    }

    @Test
    void saysSoWhenTheHookStopsWorking(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        var values = game.kernel().services().get(Values.class);
        game.kernel().settings().set(Setting.toggle("garden.steady_crops.enabled", false), true);
        game.services().steadyBlocks().report(true);
        game.warp("mini1A", "garden", "Apple", "abc");
        assertTrue(values.get(AVAILABLE).orElseThrow());
        game.services().steadyBlocks().report(false);
        game.ticks(20);
        assertFalse(values.get(AVAILABLE).orElseThrow());
        assertEquals(List.of(), game.errors());
    }
}
