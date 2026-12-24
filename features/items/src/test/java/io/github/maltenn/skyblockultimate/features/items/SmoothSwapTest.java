package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.SmoothSwaps;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SmoothSwapTest {
    @Test
    void liveSettingsHealthAndRestart(@TempDir Path folder) {
        var h = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        var registry = h.services().smoothSwaps();
        var settings = h.kernel().services().get(Settings.class);
        var values = h.kernel().services().get(Values.class);
        var enabled = Setting.toggle("items.smooth_swap.enabled", false);
        var reduced = Setting.toggle("appearance.style.reduce_motion", false);
        h.accept(new Facts.HypixelHello("PRODUCTION"));
        h.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        h.ticks(20);
        assertEquals(0, registry.duration());
        settings.set(enabled, true);
        h.kernel().features().refresh();
        assertEquals(120, registry.duration());
        assertFalse(values.get(SmoothSwap.AVAILABLE).orElseThrow());
        settings.set(reduced, true);
        settings.set(SmoothSwap.DURATION, 250L);
        assertEquals(0, registry.duration());
        settings.set(reduced, false);
        assertEquals(250, registry.duration());
        assertEquals(SmoothSwaps.Curve.GLIDE, registry.curve());
        settings.set(SmoothSwap.CURVE, "spring");
        assertEquals(SmoothSwaps.Curve.SPRING, registry.curve());
        registry.report(true);
        h.ticks(20);
        assertTrue(values.get(SmoothSwap.AVAILABLE).orElseThrow());
        long revision = registry.revision();
        h.warp("mini2A", "dynamic", "Apple", "123456781234123412341234567890ab").ticks(20);
        assertTrue(registry.revision() > revision);
        assertEquals(250, registry.duration());
        settings.set(enabled, false);
        h.kernel().features().refresh();
        assertEquals(0, registry.duration());
        assertTrue(values.get(SmoothSwap.AVAILABLE).isEmpty());
        assertTrue(h.errors().isEmpty());
    }
}
