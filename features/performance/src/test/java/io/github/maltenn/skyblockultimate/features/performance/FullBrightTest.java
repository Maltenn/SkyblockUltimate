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

class FullBrightTest {
    @Test
    void lightsTheWorldOnlyWhileOn(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini1", "crystal_hollows", "Apple", "abc");
        var registry = (RenderLimitRegistry) game.kernel().services().get(RenderLimits.class);
        var settings = game.kernel().settings();
        var enabled = Setting.toggle("performance.full_bright.enabled", false);
        assertEquals(0, registry.bright(), "off by default");
        settings.set(enabled, true);
        game.kernel().features().refresh();
        assertEquals(100, registry.bright());
        settings.set(FullBright.STRENGTH, 40L);
        assertEquals(40, registry.bright());
        var other = registry.fullBright(70);
        assertEquals(70, registry.bright(), "the strongest wins");
        other.close();
        other.close();
        assertEquals(40, registry.bright());
        game.warp("mini2", "hub", "Apple", "abc");
        assertEquals(40, registry.bright(), "stays on after a warp");
        settings.set(enabled, false);
        game.kernel().features().refresh();
        assertEquals(0, registry.bright());
        assertThrows(IllegalArgumentException.class, () -> registry.fullBright(101));
        assertTrue(game.errors().isEmpty());
    }
}
