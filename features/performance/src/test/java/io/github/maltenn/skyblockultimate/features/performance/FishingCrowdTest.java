package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Stats;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.render.RenderLimitRegistry;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FishingCrowdTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("performance.fishing.enabled", false);
    private final List<String> events = new ArrayList<>();
    private final List<Map<String, Object>> fields = new ArrayList<>();
    private Instant now = Instant.EPOCH;
    private ReplayHarness harness;
    private RenderLimitRegistry registry;
    private Settings settings;
    private Values values;

    @BeforeEach
    void start(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        var services = harness.kernel().services();
        registry = (RenderLimitRegistry) services.get(RenderLimits.class);
        settings = services.get(Settings.class);
        values = services.get(Values.class);
        services.get(Triggers.class).listenAll((id, data) -> {
            events.add(id.value());
            fields.add(data);
        });
    }

    private void step(Stats stats) {
        harness.kernel().features().refresh();
        registry.report(stats);
        now = now.plusMillis(500);
        harness.ticks(10);
        assertTrue(harness.errors().isEmpty(), harness.errors().toString());
    }

    @Test
    void watchCastAndRelease() {
        assertTrue(registry.current().none());
        settings.set(ENABLED, true);
        step(Stats.NONE);
        step(Stats.NONE);
        assertEquals(CrowdLimits.watching(), registry.current());
        assertEquals(Ui.card(Ui.header("Crowded fishing spot", Ui.chip("Waiting for a crowd", Tone.INFO)), List.of(
                Ui.row("Bobbers", "0 hidden · 0 near"), Ui.row("Particles", "0 hidden a second"),
                Ui.row("Not working", "See /sbu status", Tone.WARNING))), FishingCrowd.content(values));
        values.publish(SkyblockValues.BOBBER_TENTHS).set(1L);
        settings.set(FishingCrowd.KEEP_PLAYERS, "Alex");
        for (int i = 0; i < 3; i++) {
            step(new Stats(1, 0, 0, 0, 0, 60, true));
        }
        assertEquals("fishing", values.get(FishingCrowd.REASON).orElseThrow());
        assertEquals(Set.of("alex"), registry.current().otherHooks().keepOwners());
        settings.set(PerformanceLimits.PRESET, "strong");
        assertEquals(50, registry.current().particlePercent());
        assertTrue(registry.current().hideOtherBobbers());
        settings.set(ENABLED, false);
        step(Stats.NONE);
        assertFalse(registry.current().otherHooks().watch());
        assertTrue(values.get(FishingCrowd.ACTIVE).isEmpty());
    }

    @Test
    void modestAndNegativeGainsUseDifferentTones() {
        values.publish(FishingCrowd.AVAILABLE).set(true);
        values.publish(FishingCrowd.FPS_OFF).set(100L);
        var on = values.publish(FishingCrowd.FPS_ON);
        var gain = values.publish(FishingCrowd.FPS_GAIN);
        for (long change : new long[]{-4, 0, 9}) {
            on.set(100 + change);
            gain.set(change);
            String comparison = (100 + change) + " now · 100 before · " + (change < 0 ? "" : "+") + change + "%";
            assertEquals(Ui.card(Ui.header("Crowded fishing spot", Ui.chip("Waiting for a crowd", Tone.INFO)), List.of(
                    Ui.row("Bobbers", "0 hidden · 0 near"), Ui.row("Particles", "0 hidden a second"),
                    Ui.row("FPS", comparison, change < 0 ? Tone.WARNING : Tone.NEUTRAL))), FishingCrowd.content(values));
        }
    }

    @Test
    void crowdTrialPublishesOnceWithoutSwitchEvents() {
        settings.set(ENABLED, true);
        settings.set(FishingCrowd.LINGER_SECONDS, 0L);
        step(new Stats(0, 0, 0, 0, 0, 60, true));
        for (int i = 0; i < 4; i++) {
            step(new Stats(14, 0, 0, 0, 0, 60, true));
        }
        assertTrue(registry.current().hideOtherBobbers());
        assertTrue(registry.current().otherHooks().particles().contains("minecraft:fishing"));
        assertTrue(values.get(FishingCrowd.FPS_GAIN).isEmpty());
        settings.set(FishingCrowd.MEASURE, true);
        for (int i = 0; i <= 330; i++) {
            boolean on = registry.current().hideOtherBobbers();
            step(new Stats(14, on ? 12 : 0, 12, 190L * i, 41, on ? 92 : 71, true));
            if (i == 10) {
                assertEquals("measuring", values.get(FishingCrowd.REASON).orElseThrow());
                assertTrue(FishingCrowd.content(values).toString().contains("Measuring…"));
            }
        }
        assertFalse(settings.get(FishingCrowd.MEASURE));
        assertEquals(30L, values.get(FishingCrowd.FPS_GAIN).orElseThrow());
        var card = Ui.card(Ui.header("Crowded fishing spot", Ui.chip("Crowd", Tone.INFO)), List.of(
                Ui.row("Bobbers", "12 hidden · 14 near"), Ui.row("Particles", "380 hidden a second"),
                Ui.row("Splash sounds", "41 muted"), Ui.row("FPS", "92 now · 71 before · +30%", Tone.SUCCESS)));
        assertEquals(card, FishingCrowd.content(values));
        assertEquals(card, FishingCrowd.content(FishingCrowd.widget().previewReader()));
        step(new Stats(0, 0, 0, 65000, 41, 60, true));
        assertEquals(List.of("performance.fishing_on", "performance.fishing_measured", "performance.fishing_off"), events);
        assertEquals(Map.of("reason", "crowded", "hooks", 14L), fields.getFirst());
        assertEquals(Map.of("fps_on", 92L, "fps_off", 71L, "gain", 30L, "hooks", 14L), fields.get(1));
        assertEquals(12L, fields.getLast().get("hidden_peak"));
        assertEquals(CrowdLimits.watching(), registry.current());
    }
}
