package io.github.maltenn.skyblockultimate.features.performance;

import static io.github.maltenn.skyblockultimate.features.performance.FarTerrainView.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.FarTerrain.Request;
import io.github.maltenn.skyblockultimate.api.render.FarTerrain.State;
import io.github.maltenn.skyblockultimate.api.render.FarTerrain.Status;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FarTerrainViewTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("performance.far_terrain.enabled", false);
    private boolean forgotten;

    @Test
    void asksOnlyWhileOnAndFollowsItsSettings(@TempDir Path folder) {
        var module = new GeneratedModule().modules().iterator().next();
        var features = module.features().stream().filter(f -> f.id().value().equals("performance.far_terrain")).toList();
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new ModuleDescriptor(module.id(), module.dependsOn(), features));
        String profile = "00000000-0000-0000-0000-000000000001";
        game.warp("mini1", "hub", "Apple", profile);
        var settings = game.kernel().settings();
        var terrain = game.services().farTerrain();
        terrain.onForget(() -> forgotten = true);
        assertTrue(terrain.current().isEmpty());
        settings.set(ENABLED, true);
        game.kernel().features().refresh();
        assertEquals(new Request(16, true), terrain.current().orElseThrow());
        settings.set(DISTANCE, 24L);
        settings.set(KEEP, false);
        assertEquals(new Request(24, false), terrain.current().orElseThrow());

        var commands = game.services().modCommands();
        assertEquals("No terrain is remembered in this place.", commands.run("terrain").text());
        assertFalse(forgotten);
        assertTrue(commands.run("terrain forget").done());
        assertTrue(forgotten);

        terrain.report(new Status(State.OTHER_MOD, 0, 0));
        game.ticks(20);
        assertFalse(game.session().values().get(AVAILABLE).orElseThrow());
        game.warp("mini2", "dynamic", "Apple", profile);
        assertEquals(24, terrain.current().orElseThrow().distance());
        settings.set(ENABLED, false);
        game.kernel().features().refresh();
        assertTrue(terrain.current().isEmpty());
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    @Test
    void saysWhyThereIsNothing() {
        assertEquals("Remembered here: 310 chunks, 42 in view.", line(new Status(State.ON, 310, 42)));
        for (State state : State.values()) assertFalse(line(new Status(state, 0, 0)).isBlank());
    }
}
