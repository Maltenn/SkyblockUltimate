package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Distances;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Stats;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.core.render.RenderLimitRegistry;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.world.MobState;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DistanceLimitsTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("performance.distance.enabled", false);
    private ReplayHarness harness;
    private RenderLimitRegistry registry;
    private Settings settings;
    private Values values;
    private MobState mobs;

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
        mobs = (MobState) services.get(Mobs.class);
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
        assertTrue(harness.errors().isEmpty(), harness.errors().toString());
    }

    @Test
    void scopeAndDemandFollowIslandAndSettings() {
        assertTrue(registry.current().none());
        assertFalse(mobs.wanted());
        enable(true);
        assertEquals(new Distances(32, 40, 32, 24, 16, Set.of(), Set.of()), registry.current().distances());
        assertTrue(values.get(DistanceLimits.ACTIVE).orElseThrow());
        assertFalse(values.get(DistanceLimits.AVAILABLE).orElseThrow());
        assertTrue(mobs.wanted());
        settings.set(DistanceLimits.MOBS, 0L);
        assertFalse(mobs.wanted());
        settings.set(DistanceLimits.KEEP_MOBS, "Wolf");
        assertTrue(mobs.wanted());
        registry.report(new Stats(0, 0, 12, 0, 0, 0, true));
        visit("garden");
        assertTrue(values.get(DistanceLimits.AVAILABLE).orElseThrow());
        assertFalse(mobs.wanted());
        assertTrue(registry.current().none());
        assertFalse(values.get(DistanceLimits.ACTIVE).orElseThrow());
        settings.set(DistanceLimits.MOBS, 40L);
        settings.set(DistanceLimits.WHERE, "everywhere");
        assertEquals(0, registry.current().distances().mobs());
        assertEquals(32, registry.current().distances().players());
        assertFalse(mobs.wanted());
        visit("dungeon");
        assertEquals(new Distances(0, 0, 32, 0, 16, Set.of(), Set.of()), registry.current().distances());
        visit("hub");
        assertTrue(mobs.wanted());
        enable(false);
        assertFalse(mobs.wanted());
        assertTrue(values.get(DistanceLimits.ACTIVE).isEmpty());
        assertTrue(registry.current().none());
    }

    @Test
    void bodyIdsFollowReadsAndImmediateNameChanges() {
        enable(true);
        var read = new Facts.Entities("Me", 0, 64, 0, List.of(
                new SeenEntity(10, SeenEntity.MOB, null, 42, 64, 0, .6, 2.9),
                new SeenEntity(11, SeenEntity.NAME_TAG, "☠ Inferno Demonlord 15M❤", 42, 67.4, 0, .5, 1.975),
                new SeenEntity(20, SeenEntity.MOB, null, 44, 64, 0, .6, 2),
                new SeenEntity(21, SeenEntity.NAME_TAG, "[Lv90] Zombie 2,000/2,000❤", 44, 66.4, 0, .5, 1.975)));
        harness.accept(read);
        assertEquals(Set.of(10), registry.current().distances().keepIds());
        assertEquals(1L, values.get(DistanceLimits.KEPT).orElseThrow());
        long version = registry.version();
        harness.accept(read);
        assertEquals(version, registry.version());
        settings.set(DistanceLimits.KEEP_MOBS, "zom");
        assertEquals(Set.of(10, 20), registry.current().distances().keepIds());
        harness.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
        assertEquals(0L, values.get(DistanceLimits.KEPT).orElseThrow());
    }

    @Test
    void presetTracksIslandAndImmediateSettingsWithDistanceEnabled() {
        enable(true);
        settings.set(PerformanceLimits.PRESET, "strong");
        assertEquals(50, registry.current().particlePercent());
        harness.ticks(40);
        visit("garden");
        assertEquals(75, registry.current().particlePercent());
        settings.set(PerformanceLimits.PRESET, "custom");
        settings.set(PerformanceLimits.PARTICLE_PERCENT, 35L);
        assertEquals(35, registry.current().particlePercent());
        visit("hub");
        assertEquals(35, registry.current().particlePercent());
        assertEquals(40, registry.current().distances().mobs());
        settings.set(PerformanceLimits.PRESET, "off");
        assertEquals(100, registry.current().particlePercent());
    }

    @Test
    void identicalBodyIdsStillPickUpNewNameTagRules() {
        enable(true);
        settings.set(DistanceLimits.NAME_TAGS, 24L);
        settings.set(DistanceLimits.KEEP_NAMES, "Wolf");
        harness.ticks(20);
        assertTrue(registry.current().keepNames().contains("wolf"));
        settings.set(DistanceLimits.KEEP_NAMES, "Zombie");
        assertFalse(registry.current().keepNames().contains("wolf"));
        assertTrue(registry.current().keepNames().contains("zombie"));
        visit("garden");
        assertTrue(registry.current().none());
    }

    @Test
    void sharedLimitsSurviveDisable() {
        settings.set(PerformanceLimits.PRESET, "strong");
        var preset = registry.current();
        enable(true);
        settings.set(DistanceLimits.PLAYERS, 56L);
        assertEquals(56, registry.current().distances().players());
        assertFalse(registry.current().hideOtherPlayers());
        assertEquals(48, registry.current().nameTagDistance());
        settings.set(DistanceLimits.NAME_TAGS, 64L);
        assertEquals(48, registry.current().nameTagDistance());
        assertTrue(registry.current().keepNames().contains("☠"));
        enable(false);
        assertEquals(preset, registry.current());
    }
}
