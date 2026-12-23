package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.render.RenderLimitRegistry;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WhipTrailsTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("performance.whip_trails.enabled", false);
    private ReplayHarness game;
    private RenderLimitRegistry registry;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini1", "hub", "Apple", "abc");
        registry = (RenderLimitRegistry) game.kernel().services().get(RenderLimits.class);
        assertNull(registry.whipDust());
        enable(true);
    }

    private void enable(boolean value) {
        game.kernel().settings().set(ENABLED, value);
        game.kernel().features().refresh();
    }

    private boolean red(double x, double y, long ms) {
        return registry.whipDust().hide(0, 1, 1, 1, 1, 0, 0, x, y, 0, x * x + y * y, ms);
    }

    @Test
    void bothPalettesAndRounding() {
        var dust = registry.whipDust();
        for (int i = 0; i < 4; i++) {
            assertEquals(i >= 2, dust.hide(0, 1, 1, 1, 1, i % 2, 0, i, i, 0, 2 * i * i, i));
            float dark = 0.003921569f;
            boolean brown = i % 2 == 0;
            assertEquals(i >= 2, dust.hide(0, 1, 1, 1, brown ? 0.23137255f : dark,
                    brown ? 0.05098039f : dark, brown ? 0.03137255f : dark, 0, 0, i, i * i, i));
        }
    }

    @Test
    void onlyMatchingPacketsEvenOnConfirmedLine() {
        var dust = registry.whipDust();
        assertFalse(red(1, 0, 0));
        assertFalse(red(2, 0, 0));
        assertFalse(dust.hide(1, 1, 1, 1, 1, 0, 0, 3, 0, 0, 9, 0));
        assertFalse(dust.hide(0, 1, 1, 0.9f, 1, 0, 0, 3, 0, 0, 9, 0));
        assertFalse(dust.hide(0, 1, 1, 1, 1, 0, 1.0 / 255, 3, 0, 0, 9, 0));
        assertTrue(red(3, 0, 0));
    }

    @Test
    void loneDotsDuplicatesCornersReversalsGapsAndSlowLinesStay() {
        assertFalse(red(1, 0, 0));
        assertFalse(red(1, 0, 0));
        assertFalse(red(2, 0, 0));
        assertFalse(red(2, 1, 0));
        assertFalse(red(2, 0, 0));
        assertFalse(red(2, -5, 0));
        assertFalse(red(2, -6, 60));
        assertFalse(red(2, -7, 101));
        assertTrue(red(2, -8, 110));
    }

    @Test
    void liveSettingsAndInclusiveDistance() {
        var settings = game.kernel().settings();
        settings.set(WhipTrails.DISTANCE, 3L);
        settings.set(WhipTrails.WEAPON, "flay");
        for (int x = 1; x <= 4; x++) {
            assertEquals(x == 3, red(x, 0, 0));
            assertFalse(registry.whipDust().hide(0, 1, 1, 1, .003922, .003922, .003922, x, 0, 0, x * x, 0));
        }
        settings.set(WhipTrails.WEAPON, "whip");
        for (int x = 1; x <= 3; x++) {
            assertFalse(red(x, 0, 0));
            assertEquals(x == 3, registry.whipDust().hide(0, 1, 1, 1, .003922, .003922, .003922, x, 0, 0, x * x, 0));
        }
    }

    @Test
    void warpAndDisableDiscardHistory() {
        assertFalse(red(1, 0, 0));
        assertFalse(red(2, 0, 0));
        game.warp("mini2", "hub", "Apple", "abc");
        assertFalse(red(3, 0, 0));
        assertFalse(red(4, 0, 0));
        assertTrue(red(5, 0, 0));
        enable(false);
        assertNull(registry.whipDust());
        assertTrue(game.alerts().isEmpty());
        assertTrue(game.errors().isEmpty());
    }
}
