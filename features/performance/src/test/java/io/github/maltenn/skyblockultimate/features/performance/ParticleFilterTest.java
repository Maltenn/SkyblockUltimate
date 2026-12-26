package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.ParticleRules;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Stats;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Particles;
import io.github.maltenn.skyblockultimate.core.render.RenderLimitRegistry;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ParticleFilterTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("performance.particles.enabled", false);
    private Instant now = Instant.EPOCH;
    private ReplayHarness harness;
    private Settings settings;
    private Values values;
    private RenderLimitRegistry registry;

    @BeforeEach
    void start(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        var services = harness.kernel().services();
        settings = services.get(Settings.class);
        values = services.get(Values.class);
        registry = (RenderLimitRegistry) services.get(RenderLimits.class);
    }

    private void step(long seen) {
        harness.kernel().features().refresh();
        registry.report(new Stats(0, 0, 0, 0, 0, 60, true, seen, seen / 2, seen / 20, true));
        now = now.plusMillis(500);
        harness.ticks(10);
        assertTrue(harness.errors().isEmpty(), harness.errors().toString());
    }

    @Test
    void lifecycleAndIslandChanges() {
        step(0);
        assertEquals(ParticleRules.NONE, registry.current().particles());
        settings.set(ENABLED, true);
        step(0);
        assertEquals("busy", values.get(ParticleFilter.PROFILE).orElseThrow());
        assertTrue(values.get(ParticleFilter.ACTIVE).orElseThrow());
        assertEquals(60, registry.current().particles().percent().get("minecraft:dust"));
        settings.set(PerformanceLimits.PRESET, "strong");
        assertEquals(50, registry.current().particlePercent());
        assertEquals(60, registry.current().particles().percent().get("minecraft:dust"));
        harness.accept(new Facts.Location("mini2A", "SKYBLOCK", null, "dungeon", null));
        step(0);
        step(0);
        assertEquals("combat", values.get(ParticleFilter.PROFILE).orElseThrow());
        assertFalse(registry.current().particles().percent().containsKey("minecraft:dust"));
        settings.set(ParticleFilter.PRESET, "custom");
        settings.set(ParticleFilter.HITS, 7L);
        settings.set(ParticleFilter.NEVER_HIDE, "note,heart");
        assertEquals(7, registry.current().particles().percent().get("minecraft:crit"));
        assertEquals(2L, values.get(ParticleFilter.PROTECTED).orElseThrow());
        settings.set(ENABLED, false);
        step(0);
        assertEquals(ParticleRules.NONE, registry.current().particles());
        assertTrue(values.get(ParticleFilter.ACTIVE).isEmpty());
    }

    @Test
    void countersDriveOnePairOfTriggers() {
        List<String> events = new ArrayList<>();
        List<Map<String, Object>> fields = new ArrayList<>();
        harness.kernel().services().get(Triggers.class).listenAll((id, data) -> {
            events.add(id.value());
            fields.add(data);
        });
        settings.set(ParticleFilter.STORM_LINGER, 0L);
        settings.set(ENABLED, true);
        for (int i = 1; i <= 5; i++) step(i * 1000L);
        assertEquals(List.of("performance.particles_storm"), events);
        assertEquals(Map.of("rate", 2000L, "island", "hub"), fields.getFirst());
        assertTrue(values.get(ParticleFilter.IN_STORM).orElseThrow());
        assertTrue(values.get(ParticleFilter.AVAILABLE).orElseThrow());
        assertTrue(values.get(ParticleFilter.BLOCK_HOOK).orElseThrow());
        assertEquals(2000L, values.get(ParticleFilter.SEEN_PER_SECOND).orElseThrow());
        assertEquals(1000L, values.get(ParticleFilter.DROPPED_PER_SECOND).orElseThrow());
        assertEquals(50L, values.get(ParticleFilter.SHARE_DROPPED).orElseThrow());
        assertEquals(100L, values.get(ParticleFilter.BLOCK_EFFECTS_PER_SECOND).orElseThrow());
        assertEquals(30, registry.current().particles().percent().get("minecraft:dust"));
        for (int i = 0; i < 11; i++) step(5000);
        assertEquals(List.of("performance.particles_storm", "performance.particles_calm"), events);
        assertEquals(Map.of("peak_rate", 2000L, "seconds", 2L), fields.getLast());
        assertTrue(values.get(ParticleFilter.SHARE_DROPPED).isEmpty());
        assertEquals(60, registry.current().particles().percent().get("minecraft:dust"));
    }

    private void installWatchService() {
        var watched = new HashSet<String>();
        harness.services().setParticles(new Particles() {
            @Override public boolean available() { return true; }
            @Override public Set<String> watched() { return Set.copyOf(watched); }
            @Override public Subscription watch(Set<String> ids) {
                watched.addAll(ids);
                return () -> watched.removeAll(ids);
            }
        });
    }

    @Test
    void closeParticlesTracksHelpersSettingsAndReactivation() {
        installWatchService();
        var enabled = Setting.toggle("performance.close_particles.enabled", false);
        assertNull(registry.clearView());
        settings.set(enabled, true);
        harness.kernel().features().refresh();
        assertTrue(registry.clearView().hides("minecraft:crit", 2.25));
        assertFalse(registry.clearView().hides("minecraft:crit", 2.26));
        settings.set(CloseParticles.NEVER_HIDE, " CRit, , Minecraft:Flame, MOD:Star ,");
        for (String id : List.of("minecraft:crit", "minecraft:flame", "mod:star")) {
            assertFalse(registry.clearView().hides(id, 0));
        }
        settings.set(CloseParticles.DISTANCE, 0.5);
        assertFalse(registry.clearView().hides("minecraft:dust", 0.26));
        var watch = harness.kernel().services().get(Particles.class).watch(Set.of("minecraft:dust"));
        harness.ticks(10);
        var view = registry.clearView();
        assertFalse(view.hides("minecraft:dust", 0.25));
        harness.ticks(10);
        assertSame(view, registry.clearView());
        watch.close();
        harness.ticks(10);
        assertTrue(registry.clearView().hides("minecraft:dust", 0.25));
        settings.set(enabled, false);
        harness.kernel().features().refresh();
        settings.set(CloseParticles.DISTANCE, 4.0);
        harness.ticks(10);
        assertNull(registry.clearView());
        settings.set(enabled, true);
        harness.kernel().features().refresh();
        assertTrue(registry.clearView().hides("minecraft:dust", 16));
        assertFalse(registry.clearView().hides("minecraft:crit", 1));
        assertTrue(harness.errors().isEmpty());
    }

    @Test
    void closeParticlesKeepsBothWarningFamiliesOnlyInCombat() {
        settings.set(Setting.toggle("performance.close_particles.enabled", false), true);
        harness.kernel().features().refresh();
        for (String mode : List.of("dungeon", "hub", "kuudra", "garden")) {
            harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
            boolean combat = mode.equals("dungeon") || mode.equals("kuudra");
            for (var family : List.of(ParticleCategory.DUST, ParticleCategory.SPELLS)) {
                for (String id : family.ids) assertEquals(!combat, registry.clearView().hides(id, 1), mode + id);
            }
            assertTrue(registry.clearView().hides("minecraft:crit", 1));
        }
    }

    @Test
    void watchChangesAndBlockWarningRefreshWithoutNewDrops() {
        installWatchService();
        settings.set(ENABLED, true);
        step(0);
        var watch = harness.kernel().services().get(Particles.class).watch(Set.of("minecraft:dust"));
        step(0);
        assertEquals(Set.of("minecraft:dust"), registry.current().particles().neverHide());
        long version = registry.version();
        step(0);
        assertEquals(version, registry.version());
        watch.close();
        step(0);
        assertTrue(registry.current().particles().neverHide().isEmpty());

        registry.report(Stats.NONE);
        harness.ticks(10);
        assertFalse(ParticleFilter.content(values).toString().contains("Blocks not working"));
        settings.set(ParticleFilter.CRACKS, true);
        assertTrue(ParticleFilter.content(values).toString().contains("Blocks not working"));
    }

    @Test
    void preview() {
        assertEquals(Ui.card(Ui.header("Particles", Ui.chip("Crowded island", Tone.INFO)), List.of(
                Ui.row("Hidden", "820 a second · 64% of all"), Ui.row("Block effects hidden", "40 a second"), Ui.row("Kept", "6 kinds for helpers"))),
                ParticleFilter.content(ParticleFilter.widget().previewReader()));
    }
}
