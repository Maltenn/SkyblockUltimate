package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ScreenshotCopyTest {
    @Test void optInAndWarp(@TempDir Path folder) {
        var module = new GeneratedModule().modules().iterator().next();
        var features = module.features().stream().filter(f -> f.id().value().equals("everyday.screenshots")).toList();
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new ModuleDescriptor(module.id(), module.dependsOn(), features));
        String profile = "00000000-0000-0000-0000-000000000001";
        game.warp("mini1", "hub", "Apple", profile);
        var registry = game.services().screenshots();
        var enabled = Setting.toggle("everyday.screenshots.enabled", false);
        assertFalse(registry.requested());
        game.kernel().settings().set(enabled, true);
        game.kernel().features().refresh();
        assertTrue(registry.requested());
        assertFalse(game.session().values().get(ScreenshotCopy.AVAILABLE).orElseThrow());
        registry.report(true);
        game.ticks(20);
        assertTrue(game.session().values().get(ScreenshotCopy.AVAILABLE).orElseThrow());
        game.warp("mini2", "dynamic", "Apple", profile);
        assertTrue(registry.requested());
        assertTrue(game.session().values().get(ScreenshotCopy.AVAILABLE).orElseThrow());
        game.kernel().settings().set(enabled, false);
        game.kernel().features().refresh();
        assertFalse(registry.requested());
        assertTrue(game.session().values().get(ScreenshotCopy.AVAILABLE).isEmpty());
        assertTrue(game.alerts().isEmpty());
        assertTrue(game.errors().isEmpty());
    }
}
