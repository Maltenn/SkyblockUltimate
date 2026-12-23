package io.github.maltenn.skyblockultimate.features.social;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RealPlayersTest {
    @Test void followsSkyblockSwitchHealthAndWarp(@TempDir Path dir) {
        var game = ReplayHarness.withServices(dir, Instant::now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        var registry = game.services().socialPlayers();
        var values = game.kernel().services().get(Values.class);
        var enabled = Setting.toggle("social.real_players.enabled", true);
        registry.report(true);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        assertFalse(registry.active());
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        assertTrue(registry.active());
        assertTrue(values.get(RealPlayers.AVAILABLE).orElseThrow());
        game.warp("mini2", "hub", "Apple", "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa");
        assertTrue(registry.active());
        registry.report(false);
        assertFalse(values.get(RealPlayers.AVAILABLE).orElseThrow());
        game.kernel().settings().set(enabled, false);
        game.kernel().features().refresh();
        registry.report(true);
        assertFalse(registry.active());
        assertTrue(values.get(RealPlayers.AVAILABLE).isEmpty());
        game.kernel().settings().set(enabled, true);
        game.kernel().features().refresh();
        assertTrue(registry.active());
        game.accept(new Facts.Location("lobby", "LOBBY", null, null, null));
        assertFalse(registry.active());
    }
}
