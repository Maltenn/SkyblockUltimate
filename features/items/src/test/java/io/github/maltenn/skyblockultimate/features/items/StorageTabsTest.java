package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StorageTabsTest extends StorageReplay {
    @Test void liveModesAndLockedSlots() {
        start();
        profile("Apple", 1);
        open("Storage", 54, named(9, "purple_stained_glass_pane", "Ender Chest Page 1"),
                named(10, "red_stained_glass_pane", "Locked Page"), icon(29, "chest"));
        assertEquals(2, stat("unseen_pages"));
        open("Ender Chest", 54, diamonds(1));
        assertEquals(MenuButtons.State.CURRENT, tabs().getFirst().state());
        assertEquals(2, tabs().size());
        game.services().menuSearch().set("diamond");
        assertEquals("EC 1 · 1", tabs().getFirst().label());
        assertEquals(1, tabs().size());
        game.services().menuSearch().clear();
        for (String mode : List.of("dynamic", "rift", "hub")) {
            game.accept(new Facts.Location("mini1", "SKYBLOCK", null, mode, null));
            profile("Apple", 1);
            open("Ender Chest", 54, diamonds(1));
            assertFalse(tabs().isEmpty());
            for (var tab : tabs()) {
                assertEquals(Islands.id(mode).equals(Islands.id("rift")), tab.state() == MenuButtons.State.DISABLED);
                assertTrue(tab.label().length() <= 24);
            }
        }
    }
}
