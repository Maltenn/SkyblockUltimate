package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.render.RenderLimitRegistry;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EntityLooksTest {
    @Test
    void offByDefaultAndOnlyOnSkyblock(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        var registry = (RenderLimitRegistry) game.kernel().services().get(RenderLimits.class);
        var fire = Setting.toggle("performance.entity_fire.enabled", false);
        var name = Setting.toggle("performance.own_name.enabled", false);
        game.warp("mini1", "hub", "Apple", "abc");
        assertFalse(registry.hidesEntityFire());
        assertFalse(registry.showsOwnName());

        game.kernel().settings().set(fire, true);
        game.kernel().features().refresh();
        assertTrue(registry.hidesEntityFire());
        assertFalse(registry.showsOwnName());
        game.kernel().settings().set(name, true);
        game.kernel().features().refresh();
        game.warp("mini2", "crimson_isle", "Apple", "abc");
        assertTrue(registry.hidesEntityFire());
        assertTrue(registry.showsOwnName());
        assertEquals(RenderLimits.Limits.NONE, registry.current(), "nothing else changes");

        var other = registry.hideEntityFire();
        game.kernel().settings().set(fire, false);
        game.kernel().settings().set(name, false);
        game.kernel().features().refresh();
        assertTrue(registry.hidesEntityFire(), "another feature still asks for it");
        assertFalse(registry.showsOwnName());
        other.close();
        other.close();
        assertFalse(registry.hidesEntityFire());
        assertEquals(List.of(), game.errors());
    }
}
