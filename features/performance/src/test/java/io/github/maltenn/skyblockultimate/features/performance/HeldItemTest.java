package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.HeldItems;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.render.HeldItemRegistry;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class HeldItemTest {
    @Test
    void liveSettingsHealthWarpAndOff(@TempDir Path folder) {
        var h = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        var services = h.kernel().services();
        var settings = services.get(Settings.class);
        var values = services.get(Values.class);
        var registry = (HeldItemRegistry) services.get(HeldItems.class);
        var enabled = Setting.toggle("performance.held_item.enabled", false);
        h.accept(new Facts.HypixelHello("PRODUCTION"));
        h.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        h.ticks(20);
        assertNull(registry.current());
        settings.set(enabled, true);
        h.kernel().features().refresh();
        assertEquals(new HeldItems.View(80, 0, 0, 0, 100, false, false), registry.current());
        assertFalse(values.get(HeldItem.AVAILABLE).orElseThrow());
        registry.report(true);
        h.ticks(20);
        assertTrue(values.get(HeldItem.AVAILABLE).orElseThrow());
        settings.set(HeldItem.SIZE, 90L);
        settings.set(HeldItem.SIDEWAYS, -10L);
        settings.set(HeldItem.HEIGHT, 10L);
        settings.set(HeldItem.DEPTH, -15L);
        settings.set(HeldItem.SPEED, 160L);
        settings.set(HeldItem.STEADY, true);
        settings.set(HeldItem.ABILITY, true);
        var view = new HeldItems.View(90, -10, 10, -15, 160, true, true);
        assertEquals(view, registry.current());
        settings.set(HeldItem.TIP, 30L);
        settings.set(HeldItem.ITEMS, "Hyperion 60, , nothing, terminator: 110%");
        var own = registry.current();
        assertEquals(new HeldItems.Turn(30, 0, 0), own.turn());
        assertEquals(60, own.size("Heroic Hyperion ✪✪"));
        assertEquals(110, own.size("Terminator"));
        assertEquals(90, own.size("Juju Shortbow"));
        settings.set(HeldItem.TIP, 0L);
        settings.set(HeldItem.ITEMS, "");
        assertEquals(view, registry.current());
        h.warp("mini2A", "dynamic", "Apple", "123456781234123412341234567890ab").ticks(20);
        assertEquals(1, registry.handles());
        assertEquals(view, registry.current());
        h.accept(new Facts.Location("lobby", "LOBBY", null, null, null));
        h.ticks(20);
        assertNull(registry.current());
        h.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        h.ticks(20);
        assertEquals(view, registry.current());
        settings.set(enabled, false);
        h.kernel().features().refresh();
        assertEquals(0, registry.handles());
        assertTrue(values.get(HeldItem.AVAILABLE).isEmpty());
        assertTrue(h.errors().isEmpty());
    }
}
