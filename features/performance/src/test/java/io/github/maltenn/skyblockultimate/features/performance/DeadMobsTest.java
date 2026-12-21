package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Dying;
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

class DeadMobsTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("performance.dead.enabled", false);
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
    void defaultsSettingsAndShutdown() {
        assertTrue(registry.current().none());
        assertFalse(mobs.wanted());
        enable(true);
        assertEquals(new Dying(true, true, false, Set.of()), registry.current().dying());
        assertTrue(mobs.wanted());
        assertTrue(values.get(DeadMobs.ACTIVE).orElseThrow());
        assertFalse(values.get(DeadMobs.AVAILABLE).orElseThrow());
        settings.set(DeadMobs.TAGS, false);
        settings.set(DeadMobs.PLAYERS, true);
        assertEquals(new Dying(true, false, true, Set.of()), registry.current().dying());
        registry.report(new Stats(0, 0, 0, 0, 0, 0, true, 0, 0, 0, false, 17));
        harness.ticks(20);
        assertEquals(17L, values.get(DeadMobs.HIDDEN).orElseThrow());
        assertTrue(values.get(DeadMobs.AVAILABLE).orElseThrow());
        enable(false);
        assertTrue(registry.current().none());
        assertFalse(mobs.wanted());
        assertTrue(values.get(DeadMobs.ACTIVE).isEmpty());
        assertTrue(harness.alerts().isEmpty());
        assertTrue(harness.links().confirmations().isEmpty());
    }

    @Test
    void usesLiveModesAndReleasesDemandOutsideScope() {
        enable(true);
        settings.set(DeadMobs.WHERE, "busy");
        assertTrue(registry.current().dying().bodies());
        visit("dynamic");
        assertFalse(mobs.wanted());
        assertFalse(values.get(DeadMobs.ACTIVE).orElseThrow());
        settings.set(DeadMobs.WHERE, "everywhere");
        assertTrue(mobs.wanted());
        assertTrue(registry.current().dying().bodies());
        for (String mode : List.of("dungeon", "kuudra", "garden")) {
            visit(mode);
            assertTrue(registry.current().none());
            assertFalse(mobs.wanted());
        }
        settings.set(DeadMobs.WHERE, "busy");
        visit("mining_3");
        assertTrue(registry.current().dying().bodies());
        assertTrue(mobs.wanted());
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
        assertEquals(Set.of(10), registry.current().dying().keepIds());
        assertEquals(1L, values.get(DeadMobs.KEPT).orElseThrow());
        long version = registry.version();
        harness.accept(read);
        assertEquals(version, registry.version());
        settings.set(DeadMobs.KEEP_BOSSES, false);
        assertFalse(mobs.wanted());
        assertTrue(registry.current().dying().keepIds().isEmpty());
        settings.set(DeadMobs.KEEP_MOBS, " wolf, ZOM ");
        assertTrue(mobs.wanted());
        harness.accept(read);
        assertEquals(Set.of(20), registry.current().dying().keepIds());
        settings.set(DeadMobs.KEEP_BOSSES, true);
        assertEquals(Set.of(10, 20), registry.current().dying().keepIds());
        harness.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
        assertEquals(0L, values.get(DeadMobs.KEPT).orElseThrow());
    }
}
