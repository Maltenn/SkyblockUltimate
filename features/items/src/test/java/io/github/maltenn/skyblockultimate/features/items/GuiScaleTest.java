package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuScale.Config;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GuiScaleTest {
    @Test
    void settingsAndLastCommandShareOneRequest(@TempDir Path folder) {
        var module = new GeneratedModule().modules().iterator().next();
        var only = module.features().stream().filter(f -> f.id().equals(Id.of("items.gui_scale"))).toList();
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new ModuleDescriptor(module.id(), module.dependsOn(), only));
        var settings = game.kernel().settings();
        var r = game.services().menuScale();
        assertEquals(1, r.version());
        assertEquals(new Config(1, Map.of(), 1, false, false, .6, false), r.current());
        assertEquals(1, r.menuFactor(null, 2, 960, 540, 176, 222));
        assertEquals(1, r.tooltipFactor(true, 2, 800, 540));
        settings.set(GuiScale.MENU, .75);
        settings.set(GuiScale.MENUS, "broken");
        assertEquals(2, r.version());
        assertEquals(.75, r.menuFactor(null, 2, 960, 540, 176, 222));
        r.report(true, true);
        assertTrue(GuiScale.command(settings, r, "last 0.8").startsWith("Open a menu and close it"));
        r.opened("bazaar_item");
        assertEquals("Bazaar item menus now 1.25x.", GuiScale.command(settings, r, "last 1.25"));
        assertEquals("bazaar_item=1.25", settings.get(GuiScale.MENUS));
        assertEquals(1.25, r.menuFactor("bazaar_item", 2, 960, 540, 176, 222));
        GuiScale.command(settings, r, "last reset");
        assertEquals("", settings.get(GuiScale.MENUS));
        settings.set(GuiScale.MENUS, "player_inventory=1.5");
        assertEquals(1.5, r.menuFactor("player_inventory", 2, 960, 540, 176, 166));
        GuiScale.command(settings, r, "tooltip 1.25");
        assertEquals(1.25, r.tooltipFactor(true, 2, 400, 540));
        settings.set(GuiScale.ENABLED, false);
        game.kernel().features().refresh();
        assertSame(Config.NONE, r.current());
        assertEquals(1, r.menuFactor("player_inventory", 2, 960, 540, 176, 166));
        assertEquals(1, r.tooltipFactor(true, 2, 400, 540));
        assertTrue(game.errors().isEmpty(), game.errors()::toString);
    }
}
