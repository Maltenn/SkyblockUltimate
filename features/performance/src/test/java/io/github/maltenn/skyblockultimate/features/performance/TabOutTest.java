package io.github.maltenn.skyblockultimate.features.performance;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.render.GameWindow;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.core.render.GameWindowRegistry;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TabOutTest {
    @Test
    void worksOnTheTitleScreenAndKeepsThePlayersChoice(@TempDir Path folder) {
        var h = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        var window = (GameWindowRegistry) h.kernel().services().get(GameWindow.class);
        var settings = h.kernel().services().get(Settings.class);
        h.ticks(20);
        assertEquals(30, window.unfocusedLimit(), "before any server");
        assertTrue(window.leaveExclusive(true), "what another mod chose for the player is undone once");
        assertFalse(window.leaveExclusive(false));

        settings.set(TabOut.FPS, 60L);
        assertEquals(60, window.unfocusedLimit());

        assertFalse(window.leaveExclusive(true), "the player picked it in the video settings");
        assertFalse(settings.get(TabOut.BORDERLESS), "so our switch goes off, also for the next start");
        assertFalse(window.leaveExclusive(true));

        settings.set(TabOut.BORDERLESS, true);
        assertTrue(window.leaveExclusive(true), "asked for again");

        settings.set(Setting.toggle("performance.tab_out.enabled", true), false);
        h.kernel().features().refresh();
        assertEquals(GameWindowRegistry.NONE, window.unfocusedLimit());
        assertFalse(window.leaveExclusive(true));
        assertTrue(h.errors().isEmpty());
    }

    @Test
    void aGameThatStartsBorderlessIsLeftAlone(@TempDir Path folder) {
        var h = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        var window = (GameWindowRegistry) h.kernel().services().get(GameWindow.class);
        h.ticks(20);
        assertFalse(window.leaveExclusive(false));
        assertFalse(window.leaveExclusive(true), "picked later");
        assertFalse(h.kernel().services().get(Settings.class).get(TabOut.BORDERLESS));
    }
}
