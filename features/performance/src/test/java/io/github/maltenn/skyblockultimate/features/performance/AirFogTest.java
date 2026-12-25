package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.render.RenderLimitRegistry;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AirFogTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("performance.air_fog.enabled", false);
    private ReplayHarness game;
    private RenderLimitRegistry registry;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        registry = (RenderLimitRegistry) game.kernel().services().get(RenderLimits.class);
        warp("crimson_isle");
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void enable(boolean on) {
        game.kernel().settings().set(ENABLED, on);
        game.kernel().features().refresh();
    }

    private void warp(String mode) {
        game.warp("mini-" + mode, mode, "Apple", "abc");
    }

    @Test
    void offUntilAskedAndReleased() {
        assertEquals(0, registry.clearAir());
        enable(true);
        assertEquals(256, registry.clearAir());
        game.kernel().settings().set(AirFog.DISTANCE, 128L);
        assertEquals(128, registry.clearAir());
        enable(false);
        assertEquals(0, registry.clearAir());
    }

    @Test
    void followsTheIsland() {
        enable(true);
        warp("hub");
        assertEquals(0, registry.clearAir());
        warp("crimson_isle");
        assertEquals(256, registry.clearAir());
        game.kernel().settings().set(AirFog.ISLANDS, "");
        assertEquals(0, registry.clearAir());
    }

    @Test
    void dungeonsKuudraAndUnknownIslandsKeepTheirFog() {
        enable(true);
        game.kernel().settings().set(AirFog.ISLANDS, "all, dungeon, kuudras_hollow, kuudra, new_place");
        for (String mode : List.of("dungeon", "kuudra", "kuudras_hollow", "new_place")) {
            warp(mode);
            assertEquals(0, registry.clearAir(), mode);
        }
        warp("combat_3");
        assertEquals(256, registry.clearAir());
    }

    @Test
    void theFarthestRequestWinsAndClosesOnce() {
        enable(true);
        var near = registry.clearAir(100);
        var far = registry.clearAir(400);
        assertEquals(400, registry.clearAir());
        far.close();
        far.close();
        assertEquals(256, registry.clearAir());
        near.close();
        assertThrows(IllegalArgumentException.class, () -> registry.clearAir(0));
    }
}
