package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.WaypointStyle.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WaypointStyleTest {
    @Test
    void onlyEffectiveChangesPublishAndDisableReleasesTheHandle(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        Settings settings = game.kernel().settings();
        var looks = game.services().markerLooks();
        for (String category : MarkerLook.CATEGORIES) assertSame(MarkerLook.KEEP, looks.look(category));
        assertSame(MarkerLook.KEEP, looks.look(null));
        settings.set(OPACITY, 60L);
        for (String category : MarkerLook.CATEGORIES) assertEquals(60, looks.look(category).opacity());
        settings.set(DIANA, "beam_height=20 opacity=30");
        assertEquals(30, looks.look("diana").opacity());
        assertEquals(20, looks.look("diana").beamHeight());
        assertEquals(60, looks.look("personal").opacity());
        assertEquals(0, looks.look("personal").beamHeight());
        var later = looks.apply(Map.of());
        settings.set(DIANA, "bad beam_height=20 opacity=30");
        assertSame(MarkerLook.KEEP, looks.look("diana"));
        later.close();
        assertEquals(30, looks.look("diana").opacity());
        settings.set(DIANA, "bad opacity=100");
        assertSame(MarkerLook.KEEP, looks.look("diana"));
        settings.reset(DIANA);
        assertEquals(60, looks.look("diana").opacity());
        settings.set(ENABLED, false);
        game.kernel().features().refresh();
        for (String category : MarkerLook.CATEGORIES) assertSame(MarkerLook.KEEP, looks.look(category));
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }
}
