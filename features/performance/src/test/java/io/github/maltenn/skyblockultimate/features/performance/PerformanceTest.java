package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PerformanceTest {
    @TempDir
    Path folder;

    @Test
    void presetsReachTheRenderLimitsPerIsland() {
        List<ModuleDescriptor> modules = new GeneratedModule().modules();
        ReplayHarness harness = ReplayHarness.withServices(folder,
                (InstantSource) () -> Instant.parse("2026-12-14T12:00:00Z"), modules.toArray(ModuleDescriptor[]::new));
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        RenderLimits limits = harness.kernel().services().get(RenderLimits.class);
        Settings settings = harness.kernel().services().get(Settings.class);
        assertTrue(limits.current().none(), "off until the player picks a preset");

        settings.set(PerformanceLimits.PRESET, "strong");
        harness.ticks(1);
        assertFalse(limits.current().hideOtherPlayers(), "no preset hides players");
        assertEquals(48, limits.current().nameTagDistance());

        harness.accept(new Facts.Location("mini2B", "SKYBLOCK", null, "garden", null));
        harness.ticks(20);
        assertFalse(limits.current().hideOtherPlayers());

        settings.set(PerformanceLimits.PRESET, "custom");
        settings.set(PerformanceLimits.HIDDEN_PARTICLES, "crit, minecraft:flame");
        assertEquals(Set.of("minecraft:crit", "minecraft:flame"), limits.current().hiddenParticles());
        assertTrue(limits.current().keepNames().contains("slayer"));
        settings.set(PerformanceLimits.HIDDEN_PARTICLES, "Crit, minecraft:Smoke");
        assertEquals(Set.of("minecraft:crit", "minecraft:smoke"), limits.current().hiddenParticles(),
                "a capital letter still names the particle");
    }

    @Test
    void hidingPlayersWorksUnderEveryPreset() {
        List<ModuleDescriptor> modules = new GeneratedModule().modules();
        ReplayHarness harness = ReplayHarness.withServices(folder,
                (InstantSource) () -> Instant.parse("2026-12-14T12:00:00Z"), modules.toArray(ModuleDescriptor[]::new));
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        RenderLimits limits = harness.kernel().services().get(RenderLimits.class);
        Settings settings = harness.kernel().services().get(Settings.class);
        for (String preset : List.of("off", "light", "strong", "custom")) {
            settings.set(PerformanceLimits.PRESET, preset);
            settings.set(PerformanceLimits.HIDE_PLAYERS, "busy");
            harness.ticks(1);
            assertTrue(limits.current().hideOtherPlayers(), preset);
            settings.set(PerformanceLimits.HIDE_PLAYERS, "off");
            harness.ticks(1);
            assertFalse(limits.current().hideOtherPlayers(), preset);
        }

        settings.set(PerformanceLimits.PRESET, "off");
        settings.set(PerformanceLimits.HIDE_PLAYERS, "busy");
        harness.accept(new Facts.Location("mini2B", "SKYBLOCK", null, "garden", null));
        harness.ticks(20);
        assertTrue(limits.current().none(), "the Garden is not a busy island");
    }

    @Test
    void crowdedIslandsCanHaveTheirOwnPresetAndFightsKeepTheirParticles() {
        List<ModuleDescriptor> modules = new GeneratedModule().modules();
        ReplayHarness harness = ReplayHarness.withServices(folder,
                (InstantSource) () -> Instant.parse("2026-12-14T12:00:00Z"), modules.toArray(ModuleDescriptor[]::new));
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        RenderLimits limits = harness.kernel().services().get(RenderLimits.class);
        Settings settings = harness.kernel().services().get(Settings.class);
        settings.set(PerformanceLimits.PRESET_BUSY, "strong");
        harness.ticks(1);
        assertEquals(48, limits.current().nameTagDistance());
        assertEquals(50, limits.current().particlePercent());

        harness.accept(new Facts.Location("mini2B", "SKYBLOCK", null, "garden", null));
        harness.ticks(20);
        assertTrue(limits.current().none(), "the main preset is still off");

        settings.set(PerformanceLimits.PRESET, "strong");
        harness.ticks(1);
        assertEquals(75, limits.current().particlePercent());
        for (String fight : List.of("dungeon", "kuudra")) {
            harness.accept(new Facts.Location("mini3C", "SKYBLOCK", null, fight, null));
            harness.ticks(20);
            assertEquals(100, limits.current().particlePercent(), fight);
            assertEquals(15, limits.current().maxDamageNumbers(), fight);
        }
    }
}
