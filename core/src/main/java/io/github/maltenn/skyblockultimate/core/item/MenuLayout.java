package io.github.maltenn.skyblockultimate.core.item;

import java.util.Objects;
import java.util.Set;

/**
 * What the data repository confirms about one SkyBlock menu type (design-language.md section 9.5):
 * whether its items are buttons or storage, and which of its slots hold filler panes. Only a menu
 * listed here may have its filler hidden or its wells removed; every other menu is drawn as sent.
 *
 * @param type the menu type, as {@code Menu.type()} gives it ({@code skyblock_menu})
 * @param kind buttons (SkyBlock Menu, Skills, Collections) or storage (backpacks, ender chest)
 * @param filler slot numbers of the menu (0 is the top left) that hold a filler pane
 */
public record MenuLayout(String type, Kind kind, Set<Integer> filler) {
    public enum Kind {
        /** Items are buttons: they draw straight on the panel, without wells. */
        BUTTONS,
        /** Items are stored: every slot keeps its well. */
        STORAGE
    }

    public MenuLayout {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(kind, "kind");
        filler = Set.copyOf(filler);
    }
}
