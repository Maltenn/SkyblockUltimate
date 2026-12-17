package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/** Where the stack is being drawn, independent of which menu is open. */
@Experimental
public enum SlotSurface {
    /** The container's own slots. */
    MENU,
    /** Player slots in any container, including the inventory screen. */
    INVENTORY,
    /** In-game hotbar and offhand. */
    HOTBAR
}
