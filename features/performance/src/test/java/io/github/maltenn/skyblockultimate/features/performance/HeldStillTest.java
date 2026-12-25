package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.HeldItems;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.core.render.HeldItemRegistry;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HeldStillTest {
    @Test
    void onByDefaultThroughAWarpAndOff(@TempDir Path folder) {
        var h = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        var registry = (HeldItemRegistry) h.kernel().services().get(HeldItems.class);
        assertFalse(registry.still());
        h.accept(new Facts.HypixelHello("PRODUCTION"));
        h.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        h.ticks(20);
        assertTrue(registry.still());
        assertNull(registry.current(), "size and swing stay vanilla");
        h.warp("mini2A", "dynamic", "Apple", "123456781234123412341234567890ab").ticks(20);
        assertTrue(registry.still());
        h.kernel().services().get(Settings.class).set(Setting.toggle("performance.held_still.enabled", true), false);
        h.kernel().features().refresh();
        assertFalse(registry.still());
        assertTrue(h.errors().isEmpty());
    }
}
