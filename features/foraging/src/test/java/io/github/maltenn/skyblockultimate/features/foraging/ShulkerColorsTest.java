package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.ShulkerLooks;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.render.ShulkerLookRegistry;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ShulkerColorsTest {
    private final Setting<Boolean> enabled = Setting.toggle("foraging.shulker_colors.enabled", false);
    private ReplayHarness harness;
    private Settings settings;
    private Values values;
    private ShulkerLookRegistry registry;

    @BeforeEach
    void start(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        var services = harness.kernel().services();
        registry = (ShulkerLookRegistry) services.get(ShulkerLooks.class);
        settings = services.get(Settings.class);
        values = services.get(Values.class);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        visit("foraging_2");
    }

    private void visit(String mode) {
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
        harness.ticks(20);
    }

    private void enable(boolean on) {
        settings.set(enabled, on);
        harness.kernel().features().refresh();
    }

    @AfterEach
    void quiet() {
        assertTrue(harness.alerts().isEmpty(), harness.alerts().toString());
        assertTrue(harness.errors().isEmpty(), harness.errors().toString());
    }

    private void withdrawn() {
        assertEquals(0, registry.handles());
        assertTrue(registry.current().isEmpty());
        assertTrue(values.get(ShulkerColors.ACTIVE).isEmpty());
        assertTrue(values.get(ShulkerColors.AVAILABLE).isEmpty());
    }

    @Test
    void optInAndFollowLiveSettingsAndMode() {
        withdrawn();
        enable(true);
        assertEquals(Map.of("green", "magenta"), registry.current());
        assertTrue(values.get(ShulkerColors.ACTIVE).orElseThrow());
        assertFalse(values.get(ShulkerColors.AVAILABLE).orElseThrow());
        registry.report(true);
        harness.ticks(20);
        assertTrue(values.get(ShulkerColors.AVAILABLE).orElseThrow());
        settings.set(ShulkerColors.HIDEONLEAF, "cyan");
        assertEquals(Map.of("green", "cyan"), registry.current());
        settings.set(ShulkerColors.HIDEONLEAF, "off");
        assertTrue(registry.current().isEmpty());
        assertFalse(values.get(ShulkerColors.ACTIVE).orElseThrow());
        visit("foraging_3");
        var canyon = registry.current();
        assertEquals(Map.of("yellow", "magenta", "brown", "magenta", "orange", "magenta"), canyon);
        visit("foraging_3");
        settings.set(ShulkerColors.HIDEONLEAF, "red");
        assertSame(canyon, registry.current());
        settings.set(ShulkerColors.HIDEONSUN, "orange");
        assertEquals(Map.of("yellow", "orange", "brown", "orange"), registry.current());
        enable(false);
        withdrawn();
    }

    @Test
    void warpReleasesAndRestoresExactlyOneHandle() {
        enable(true);
        harness.warp("mini2B", "hub", "Apple", "123456781234123412341234567890ab").ticks(20);
        withdrawn();
        harness.warp("mini3C", "foraging_2", "Apple", "123456781234123412341234567890ab").ticks(20);
        assertEquals(1, registry.handles());
        assertEquals(Map.of("green", "magenta"), registry.current());
    }
}
