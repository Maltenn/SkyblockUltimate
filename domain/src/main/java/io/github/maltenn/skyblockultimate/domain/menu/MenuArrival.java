package io.github.maltenn.skyblockultimate.domain.menu;

/**
 * Tells when an opened chest menu has all its items. Hypixel sends many menus slot by slot, from the first
 * to the last and then the player's own inventory, and a client tick can fall in between: in 67 of the 1,197
 * menus of our recordings the first look found only the upper slots and the next tick the rest. The packets
 * that end a menu are the ones SkyHanni waits for (OtherInventoryData.kt): all contents at once, or a slot
 * behind the menu's own.
 */
public final class MenuArrival {
    /** How often a half filled menu is looked at before it is taken as it is: the sign may never come. */
    static final int PATIENCE = 3;

    private int container = -1;
    private int slots;
    private boolean ended;
    private int looks;

    public void opened(int container, int slots) {
        this.container = container;
        this.slots = slots;
        ended = false;
        looks = 0;
    }

    /** A packet with all contents of a container. */
    public void contents(int container) {
        ended |= container == this.container;
    }

    /** A packet with one slot of a container. */
    public void slot(int container, int slot) {
        ended |= container == this.container && slot >= slots;
    }

    /** Whether the menu can be read now. Asked once per tick, with the number of its slots that are filled. */
    public boolean whole(int filled) {
        return ended || filled >= slots || filled > 0 && ++looks > PATIENCE;
    }
}
