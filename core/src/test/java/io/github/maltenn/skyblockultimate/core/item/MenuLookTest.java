package io.github.maltenn.skyblockultimate.core.item;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.core.item.MenuLook.SlotView;
import io.github.maltenn.skyblockultimate.core.item.MenuLook.Treatment;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MenuLookTest {
    private static final String PANE = "minecraft:black_stained_glass_pane";
    private static final Optional<MenuLayout> BUTTONS =
            Optional.of(new MenuLayout("skyblock_menu", MenuLayout.Kind.BUTTONS, Set.of(0, 1, 2)));
    private static final Optional<MenuLayout> STORAGE =
            Optional.of(new MenuLayout("ender_chest", MenuLayout.Kind.STORAGE, Set.of(0)));

    private static SlotView chest(int index, String name, String id) {
        return new SlotView(index, false, id.isEmpty(), name, id);
    }

    @Test
    void fillerIsHiddenOnlyWhenTheDataConfirmsTheSlotAndItReallyIsABlankPane() {
        assertEquals(Treatment.HIDDEN, MenuLook.treat(chest(0, " ", PANE), true, BUTTONS, false));
        // Not listed as filler: a pane in slot 5 is drawn, as a bare button.
        assertEquals(Treatment.BARE, MenuLook.treat(chest(5, " ", PANE), true, BUTTONS, false));
        // Listed, but what sits there now is a real item: never hidden.
        assertEquals(Treatment.BARE, MenuLook.treat(chest(1, "Your Skills", "minecraft:diamond_sword"), true,
                BUTTONS, false));
        // A named pane is not filler (dungeon terminals and experiments use coloured panes).
        assertEquals(Treatment.BARE, MenuLook.treat(chest(2, "Click me", PANE), true, BUTTONS, false));
    }

    @Test
    void unknownMenusAndTheShowFillerSettingDrawEverythingAsSent() {
        assertEquals(Treatment.FILLED, MenuLook.treat(chest(0, " ", PANE), true, Optional.empty(), false));
        assertEquals(Treatment.BARE, MenuLook.treat(chest(0, " ", PANE), true, BUTTONS, true));
        assertEquals(Treatment.EMPTY, MenuLook.treat(chest(3, "", ""), true, Optional.empty(), false));
    }

    @Test
    void storageMenusKeepWellsAndButtonMenusDropThem() {
        assertEquals(Treatment.FILLED, MenuLook.treat(chest(4, "Backpack", "minecraft:player_head"), true, STORAGE,
                false));
        assertEquals(Treatment.EMPTY, MenuLook.treat(chest(4, "", ""), true, STORAGE, false));
        assertEquals(Treatment.BARE, MenuLook.treat(chest(4, "Your Skills", "minecraft:diamond_sword"), true, BUTTONS,
                false));
        assertEquals(Treatment.BARE, MenuLook.treat(chest(4, "", ""), true, BUTTONS, false));
    }

    @Test
    void navigationStaysAControlEverywhereOnSkyblock() {
        for (String name : List.of("Close", "Go Back", "Next Page", "Previous Page")) {
            assertEquals(Treatment.NAVIGATION, MenuLook.treat(chest(49, name, "minecraft:barrier"), true,
                    Optional.empty(), false));
            assertEquals(Treatment.NAVIGATION, MenuLook.treat(chest(49, name, "minecraft:arrow"), true, BUTTONS, false));
        }
        // Off SkyBlock a barrier named Close is just an item.
        assertEquals(Treatment.FILLED, MenuLook.treat(chest(49, "Close", "minecraft:barrier"), false, BUTTONS, false));
    }

    @Test
    void thePlayersOwnSlotsAlwaysKeepTheirWells() {
        SlotView own = new SlotView(0, true, false, " ", PANE);
        assertEquals(Treatment.FILLED, MenuLook.treat(own, true, BUTTONS, false));
        assertEquals(Treatment.EMPTY, MenuLook.treat(new SlotView(0, true, true, "", ""), true, BUTTONS, false));
    }

    @Test
    void aTrailingPageCountBecomesThePageIndicator() {
        assertEquals(new MenuLook.Title("Pets", Optional.of("2/5")), MenuLook.title("Pets (2/5)"));
        assertEquals(new MenuLook.Title("Pets", Optional.empty()), MenuLook.title("(1/3) Pets"));
        assertEquals(new MenuLook.Title("SkyBlock Menu", Optional.empty()), MenuLook.title("SkyBlock Menu"));
        assertEquals(new MenuLook.Title("(1/2)", Optional.empty()), MenuLook.title("(1/2)"));
    }
}
