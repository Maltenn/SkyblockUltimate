package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.SetBook.Kind.*;
import static io.github.maltenn.skyblockultimate.features.items.WardrobeFixtures.*;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons;

class WardrobeButtonsTest extends WardrobeSession {
    @Test void armorOnlyAndExplicitCommands() {
        var first = page(1, 3);
        open(first);
        var buttons = game.services().menuButtons().buttons(Optional.of(first));
        assertEquals("side", game.services().menuButtons().layout());
        assertEquals(List.of("wd 1", "wd 2", "wd 3"), buttons.stream().map(MenuButtons.MenuButton::command).toList());
        assertEquals(MenuButtons.State.CURRENT, buttons.getFirst().state());
        assertTrue(buttons.getFirst().label().equals("Page 1 · Worn"));
        game.kernel().settings().set(Loadouts.FAV_ARMOR, "10");
        open(page(2, 3));
        open(first);
        assertTrue(feature.buttons(Optional.of(first)).get(1).label().equals("Page 2 · Favorite"));
        game.kernel().settings().set(Wardrobe.PAGE_BUTTONS, false);
        assertTrue(feature.buttons(Optional.of(first)).isEmpty());
        game.kernel().settings().set(Wardrobe.PAGE_BUTTONS, true);
        assertTrue(feature.buttons(Optional.empty()).isEmpty());
        for (String type : List.of("equipment_and_stats", "loadouts")) {
            var menu = SetBookTest.menu(type, 1, first.items().toArray(io.github.maltenn.skyblockultimate.api.skyblock.MenuItem[]::new));
            open(menu);
            assertTrue(feature.buttons(Optional.of(menu)).isEmpty());
        }
    }
}
