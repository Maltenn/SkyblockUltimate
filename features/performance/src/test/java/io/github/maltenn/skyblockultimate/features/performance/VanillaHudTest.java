package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.HudFixes;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.render.HudFixRegistry;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VanillaHudTest {
    @Test
    void liveSettingsHealthWarpAndOff(@TempDir Path folder) {
        var h = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        var services = h.kernel().services();
        var settings = services.get(Settings.class);
        var values = services.get(Values.class);
        var registry = (HudFixRegistry) services.get(HudFixes.class);
        var enabled = Setting.toggle("performance.hud_fixes.enabled", false);
        h.accept(new Facts.HypixelHello("PRODUCTION"));
        h.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        h.ticks(20);
        assertNull(registry.current());
        settings.set(enabled, true);
        h.kernel().features().refresh();
        assertEquals(new HudFixes.View(true, false, true, true), registry.current());
        assertFalse(values.get(VanillaHud.AVAILABLE).orElseThrow());
        registry.report(true);
        h.ticks(20);
        assertTrue(values.get(VanillaHud.AVAILABLE).orElseThrow());
        settings.set(VanillaHud.CENTER, false);
        settings.set(VanillaHud.BACK, true);
        settings.set(VanillaHud.STEADY, false);
        settings.set(VanillaHud.COMPACT, false);
        settings.set(VanillaHud.FRONT, true);
        var view = new HudFixes.View(false, true, false, false, true);
        assertEquals(view, registry.current());
        var other = registry.show(new HudFixes.View(true, false, false, true));
        assertTrue(registry.current().center());
        settings.set(VanillaHud.CENTER, true);
        settings.set(VanillaHud.CENTER, false);
        assertEquals(view, registry.current());
        other.close();
        h.warp("mini2A", "dynamic", "Apple", "123456781234123412341234567890ab").ticks(20);
        assertEquals(1, registry.handles());
        assertEquals(view, registry.current());
        h.accept(new Facts.Location("lobby", "LOBBY", null, null, null));
        h.ticks(20);
        // The vanilla HUD also runs outside SkyBlock.
        assertEquals(view, registry.current());
        settings.set(enabled, false);
        h.kernel().features().refresh();
        assertEquals(0, registry.handles());
        assertTrue(values.get(VanillaHud.AVAILABLE).isEmpty());
        assertTrue(h.errors().isEmpty());
    }
}
