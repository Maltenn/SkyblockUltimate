package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.Recording;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StreamerModeTest {
    @TempDir Path folder;
    private static final Setting<Boolean> ENABLED = Setting.toggle("everyday.streamer_mode.enabled", false);

    private ReplayHarness game() {
        return ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
    }

    @Test void lifecycle() {
        var game = game();
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        var settings = game.kernel().settings();
        var registry = game.services().displayMasks();
        var values = game.session().values();
        assertTrue(registry.isEmpty());
        assertFalse(settings.get(ENABLED));
        settings.set(ENABLED, true);
        game.kernel().features().refresh();
        assertTrue(values.get(DisplayMasks.STREAMER).orElseThrow());
        assertTrue(game.hud().widgets().contains(Id.of("everyday.streamer_mode")));
        assertEquals(new Blocks(false, "coords", false), registry.blocks());
        game.accept(new Facts.Location("mini115BD", "SKYBLOCK", null, "hub", null));
        String row = "12/14/26 m115BD";
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of(row))));
        String fake = registry.masks(Surface.SIDEBAR, row).getFirst().with();
        assertNotEquals("m115BD", fake);
        assertEquals(fake.substring(1), registry.masks(Surface.TAB_LIST, "Server: mini115BD").getFirst().with().substring(4));
        assertEquals("mini115BD", game.session().location().orElseThrow().serverName());
        assertEquals("m115BD", values.get(SkyblockValues.SERVER).orElseThrow());
        assertFalse(ConnectionMonitor.content(values).toString().contains("m115BD"));
        registry.masks(Surface.SIDEBAR, row);
        game.ticks(20);
        assertEquals(2L, values.get(StreamerMode.MASKED).orElseThrow());
        settings.set(StreamerMode.LOBBY, "hide");
        settings.set(StreamerMode.TAB, "hide");
        settings.set(StreamerMode.BOSS, true);
        assertEquals("m•••••", registry.masks(Surface.SIDEBAR, row).getFirst().with());
        assertEquals(new Blocks(true, "coords", true), registry.blocks());
        settings.set(ENABLED, false);
        game.kernel().features().refresh();
        assertTrue(registry.isEmpty());
        assertEquals(Blocks.NONE, registry.blocks());
        assertTrue(values.get(DisplayMasks.STREAMER).isEmpty());
        assertTrue(values.get(StreamerMode.MASKED).isEmpty());
        assertTrue(ConnectionMonitor.content(values).toString().contains("m115BD"));
        assertTrue(game.alerts().isEmpty(), game.alerts().toString());
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    @Test void replayPreservesRows() {
        var game = game();
        game.kernel().settings().set(ENABLED, true);
        int count = 0;
        for (var event : Recording.read(Path.of("../../testkit/src/test/resources/recordings/skyblock-session.jsonl")).facts()) {
            game.accept(event.fact());
            boolean sidebar = event.fact() instanceof Facts.Scoreboard;
            if (!sidebar && !(event.fact() instanceof Facts.TabList)) continue;
            var session = game.session();
            var before = session.values().get(SkyblockValues.SERVER);
            var surface = sidebar ? Surface.SIDEBAR : Surface.TAB_LIST;
            for (var row : sidebar ? session.scoreboard().lines() : session.tabList().entries()) {
                if (!StreamerPatterns.TOKEN.compiled().matcher(row.plain()).find()) continue;
                assertFalse(game.services().displayMasks().masks(surface, row.plain()).isEmpty(), row.plain());
                count++;
            }
            assertEquals(before, session.values().get(SkyblockValues.SERVER));
            assertEquals(event.fact(), sidebar ? session.scoreboard() : session.tabList());
        }
        assertEquals(5, count);
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }
}
