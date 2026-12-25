package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.State;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class QuickNavTest {
    @Test void cachedWarpFollowsSettingsAndIsland(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, Instant::now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        var registry = game.services().menuButtons();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        var first = registry.buttons(Optional.empty());
        assertTrue(first.stream().anyMatch(b -> b.id().equals("garden") && b.confirm()));
        game.kernel().settings().set(QuickNav.CONFIRM, false);
        assertTrue(registry.buttons(Optional.empty()).stream().anyMatch(b -> b.id().equals("garden") && !b.confirm()));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "garden", null));
        assertTrue(registry.buttons(Optional.empty()).stream().noneMatch(b -> b.id().equals("garden")));
        assertTrue(first.stream().anyMatch(b -> b.id().equals("garden") && b.confirm()));
        assertTrue(game.errors().isEmpty());
    }

    @Test void noTabsBesideATerminal(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, Instant::now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        var values = game.session().values();
        var count = Id.of("everyday.quicknav_count");
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "dungeon", null));
        game.accept(new Facts.MenuOpened(1, GameText.of("Click in order!"), 36));
        assertEquals(0L, values.get(count).orElseThrow());
        game.accept(new Facts.MenuClosed(1));
        game.accept(new Facts.MenuOpened(2, GameText.of("Pets (1/3)"), 54));
        assertTrue(values.get(count).map(n -> (Long) n > 0).orElseThrow());
    }

    @Test void lifecycle(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, Instant::now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        var registry = game.services().menuButtons();
        var values = game.session().values();
        var count = Id.of("everyday.quicknav_count");
        var current = Id.of("everyday.quicknav_current");
        var settings = game.kernel().settings();
        var used = new ArrayList<Object>();
        game.services().triggers().listen(Id.of("everyday.quicknav_used"), fields -> used.add(fields.get("id")));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        assertEquals(0L, values.get(count).orElseThrow());
        game.accept(new Facts.MenuOpened(1, GameText.of("Pets (1/3)"), 54));
        assertEquals("pets", values.get(current).orElseThrow());
        assertEquals(13L, values.get(count).orElseThrow());
        settings.set(QuickNav.MAX, 4L);
        assertEquals(4L, values.get(count).orElseThrow());
        settings.set(QuickNav.MARK, false);
        var buttons = registry.buttons(game.kernel().services().get(io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState.class).menu());
        assertEquals(State.DISABLED, buttons.get(1).state());
        registry.used(buttons.getFirst());
        assertEquals(List.of("storage"), used);
        game.accept(new Facts.MenuOpened(2, GameText.of("Storage"), 54));
        assertEquals("storage", values.get(current).orElseThrow());
        game.accept(new Facts.MenuClosed(2));
        assertEquals(0L, values.get(count).orElseThrow());
        assertTrue(values.get(current).isEmpty());
        settings.set(QuickNav.INVENTORY, false);
        assertTrue(registry.buttons(Optional.empty()).isEmpty());
        settings.set(QuickNav.INVENTORY, true);
        assertEquals(4, registry.buttons(Optional.empty()).size());
        settings.set(Setting.toggle("everyday.quicknav.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(registry.buttons(Optional.empty()).isEmpty());
        assertEquals(List.of(), game.errors());
    }

    @Test void theWayHomeStaysOnAnotherPlayersIsland(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, Instant::now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        var tabs = game.services().menuButtons();
        var wheel = game.services().radialMenus();
        for (String[] home : new String[][] {{"dynamic", "home", "island"}, {"garden", "garden", "garden"}}) {
            game.accept(new Facts.Location("mini1", "SKYBLOCK", null, home[0], null));
            game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of()));
            assertTrue(tabs.buttons(Optional.empty()).stream().noneMatch(b -> b.id().equals(home[1])));
            assertTrue(wheel.open().stream().noneMatch(s -> s.id().equals(home[2]) && s.state() == State.NORMAL));
            game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK GUEST"), List.of()));
            assertTrue(tabs.buttons(Optional.empty()).stream().anyMatch(b -> b.id().equals(home[1])), home[0]);
            assertTrue(wheel.open().stream().anyMatch(s -> s.id().equals(home[2]) && s.state() == State.NORMAL), home[0]);
        }
        assertEquals(List.of(), game.errors());
    }
}
