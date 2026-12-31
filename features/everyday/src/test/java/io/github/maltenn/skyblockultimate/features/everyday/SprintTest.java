package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.ThemeTokens;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.world.SprintKey;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SprintTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("everyday.sprint.enabled", true);
    private static final String PROFILE = "00000000-0000-0000-0000-000000000001";
    private ReplayHarness game;
    private Settings settings;
    private ValuePublisher<Boolean> on, toggles;

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().iterator().next();
        var sprint = module.features().stream().filter(f -> f.id().value().equals("everyday.sprint")).toList();
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new ModuleDescriptor(module.id(), module.dependsOn(), sprint));
        on = game.session().values().publish(SprintKey.ON);
        toggles = game.session().values().publish(SprintKey.TOGGLES);
        settings = game.kernel().settings();
        assertEquals(Optional.empty(), asked(), "first a look at what the player has");
        toggles.set(false);
        game.warp("mini1", "hub", "Apple", PROFILE);
    }

    @AfterEach
    void quiet() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
        assertTrue(game.alerts().isEmpty());
    }

    private Optional<Boolean> asked() {
        return game.services().sprintKey().take();
    }

    private Element icon() {
        return game.hud().widget(Id.of("everyday.sprint")).content().apply(game.session().values());
    }

    private static boolean has(Element icon, ColorRef color) {
        return ((Element.Pixels) icon).runs().stream().anyMatch(run -> run.color().equals(color));
    }

    @Test
    void setsTheOptionOnceAndLeavesItOnWarps() {
        assertEquals(Optional.of(true), asked());
        assertEquals(Optional.empty(), asked());
        game.warp("mini2", "dynamic", "Apple", PROFILE);
        assertNotEquals(Optional.of(false), asked());
        settings.set(Sprint.KEY, "hold");
        assertEquals(Optional.of(false), asked());
    }

    @Test
    void aChangeInMinecraftsControlsWins() {
        asked();
        toggles.set(true);
        toggles.set(false);
        assertEquals("hold", settings.get(Sprint.KEY));
        toggles.set(true);
        assertEquals("toggle", settings.get(Sprint.KEY));
    }

    @Test
    void offGivesTheKeyBack() {
        asked();
        settings.set(ENABLED, false);
        game.kernel().features().refresh();
        assertEquals(Optional.of(false), asked());
        toggles.set(false);
        assertEquals("toggle", settings.get(Sprint.KEY), "the choice is there when it is switched on again");
    }

    @Test
    void whoHadToggleBeforeKeepsIt() {
        asked();
        toggles.set(true);
        enable(false);
        assertEquals(Optional.of(false), asked());
        toggles.set(true); // In Controls, while the feature is off.
        enable(true);
        assertEquals(Optional.of(true), asked());
        settings.set(Sprint.KEY, "hold");
        assertEquals(Optional.of(false), asked());
        toggles.set(false);
        enable(false);
        assertEquals(Optional.of(true), asked());
    }

    @Test
    void whatIsChosenInControlsStays() {
        asked();
        toggles.set(true);
        settings.set(Sprint.KEY, "hold");
        toggles.set(false);
        toggles.set(true);
        assertEquals("toggle", settings.get(Sprint.KEY));
        asked();
        enable(false);
        assertEquals(Optional.of(true), asked());
    }

    private void enable(boolean on) {
        settings.set(ENABLED, on);
        game.kernel().features().refresh();
    }

    @Test
    void theFigureRunsOrStands() {
        assertEquals(Element.EMPTY, icon(), "nothing outside a world");
        on.set(false);
        var stands = icon();
        assertTrue(has(stands, ThemeTokens.TEXT_MUTED));
        on.set(true);
        assertTrue(has(icon(), ThemeTokens.ACCENT));
        assertNotEquals(((Element.Pixels) stands).runs().size(), ((Element.Pixels) icon()).runs().size(), "two shapes");
        settings.set(Sprint.COLOR, "FF55FF55");
        assertTrue(has(icon(), ColorRef.argb(0xFF55FF55)));
        settings.set(Sprint.ICON, "on");
        assertInstanceOf(Element.Pixels.class, icon());
        on.set(false);
        assertEquals(Element.EMPTY, icon());
    }
}
