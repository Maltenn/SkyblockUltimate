package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.api.render.CameraViews.View.*;
import static io.github.maltenn.skyblockultimate.features.everyday.CameraViewSkip.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.core.render.CameraViewRegistry;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CameraViewSkipTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("everyday.camera_views.enabled", false);
    private static final String PROFILE = "00000000-0000-0000-0000-000000000001";
    private ReplayHarness game;
    private CameraViewRegistry views;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().iterator().next();
        var camera = module.features().stream().filter(f -> f.id().value().equals("everyday.camera_views")).toList();
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new ModuleDescriptor(module.id(), module.dependsOn(), camera));
        game.warp("mini1", "hub", "Apple", PROFILE);
        views = game.services().cameraViews();
        settings = game.kernel().settings();
    }

    @AfterEach
    void quiet() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertTrue(game.alerts().isEmpty());
    }

    private void enable(boolean enabled) {
        settings.set(ENABLED, enabled);
        game.kernel().features().refresh();
    }

    @Test
    void optInUpdatesAndCleanup() {
        var values = game.session().values();
        assertEquals(0, views.handles());
        assertTrue(values.get(AVAILABLE).isEmpty());
        enable(true);
        assertEquals(FRONT, views.skipped().orElseThrow());
        assertFalse(values.get(AVAILABLE).orElseThrow());
        settings.set(SKIP, "back");
        assertEquals(BACK, views.skipped().orElseThrow());
        assertEquals(1, views.handles());
        // An unchanged setting must not take priority back from another request.
        var other = views.skip(FRONT);
        settings.set(SKIP, "back");
        assertEquals(FRONT, views.skipped().orElseThrow());
        other.close();
        views.report(true);
        game.ticks(20);
        assertTrue(values.get(AVAILABLE).orElseThrow());
        enable(false);
        assertEquals(0, views.handles());
        assertTrue(values.get(AVAILABLE).isEmpty());
    }

    @Test
    void warpsRestoreOneRequestAndCurrentHealth() {
        enable(true);
        settings.set(SKIP, "back");
        views.report(true);
        game.warp("mini2", "dynamic", "Apple", PROFILE);
        assertRestored();
        game.warp("mini3", "combat_3", "Apple", PROFILE);
        assertRestored();
    }

    private void assertRestored() {
        assertEquals(1, views.handles());
        assertEquals(BACK, views.skipped().orElseThrow());
        assertTrue(game.session().values().get(AVAILABLE).orElseThrow());
    }
}
