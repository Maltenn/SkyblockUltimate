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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SmartSkipTest {
    @Test
    void onByDefaultAndHidesNothing(@TempDir Path folder) {
        var harness = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        var services = harness.kernel().services();
        var registry = (RenderLimitRegistry) services.get(RenderLimits.class);
        Values values = services.get(Values.class);
        assertFalse(registry.skipsUnseenWork(), "only on SkyBlock");

        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", "Hub"));
        harness.ticks(20);
        assertTrue(registry.skipsUnseenWork());
        assertEquals(RenderLimits.Limits.NONE, registry.current(), "it never limits what is drawn");
        assertFalse(values.get(SmartSkip.AVAILABLE).orElseThrow());

        registry.reportUnseen(true, 120);
        harness.ticks(20);
        assertTrue(values.get(SmartSkip.AVAILABLE).orElseThrow());
        assertEquals(120L, values.get(SmartSkip.SKIPPED).orElseThrow());

        services.get(Settings.class).set(Setting.toggle("performance.smart_skip.enabled", true), false);
        harness.kernel().features().refresh();
        assertFalse(registry.skipsUnseenWork());
        assertTrue(values.get(SmartSkip.SKIPPED).isEmpty());
        assertTrue(harness.errors().isEmpty(), harness.errors().toString());
    }
}
