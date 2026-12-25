package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.render.RenderLimitRegistry;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FrostOverlayTest {
    @Test
    void keepsWhatThePlayerChoseWhereTheyChose(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini1", "safari", "Apple", "abc");
        var registry = (RenderLimitRegistry) game.kernel().services().get(RenderLimits.class);
        var settings = game.kernel().settings();
        var enabled = Setting.toggle("performance.frost.enabled", false);
        assertEquals(100, registry.frost(), "off by default");
        settings.set(enabled, true);
        game.kernel().features().refresh();
        assertEquals(0, registry.frost());
        settings.set(FrostOverlay.OPACITY, 30L);
        assertEquals(30, registry.frost());
        var other = registry.fadeFrost(10);
        assertEquals(10, registry.frost(), "the lowest wins");
        other.close();
        other.close();
        assertEquals(30, registry.frost());
        settings.set(FrostOverlay.WHERE, "safari");
        assertEquals(30, registry.frost());
        game.warp("mini2", "mining_3", "Apple", "abc");
        assertEquals(100, registry.frost());
        game.warp("mini3", "safari", "Apple", "abc");
        assertEquals(30, registry.frost());
        settings.set(enabled, false);
        game.kernel().features().refresh();
        assertEquals(100, registry.frost());
        assertThrows(IllegalArgumentException.class, () -> registry.fadeFrost(101));
        assertTrue(game.errors().isEmpty());
    }
}
