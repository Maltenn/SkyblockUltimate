package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.List;
import java.util.Optional;

/** Client-thread chest screens with no server container or inventory transfers. */
@Experimental
public interface ClientMenus {
    /** As a {@link MenuItem#itemId()}: the head of the player whose game this is. */
    String OWN_HEAD = "skyblockultimate:own_head";

    /** Opens a model until closed. Empty if busy or no player exists. */
    Optional<Subscription> open(Id owner, Model model);

    /** A local chest and its input callbacks, all on the client thread. */
    @Experimental
    interface Model {
        /** Plain display title. */
        String title();
        /** Number of nine-slot rows, from one to six. */
        int rows();
        /** Change whenever the title, size or contents change. */
        long version();
        /** Snapshot of chest slots only, numbered from zero. */
        List<MenuItem> items();
        /** Plain left (0) or right (1) click on a chest slot. */
        void click(int slot, int button);
        /**
         * The one command a left click on this slot stands for, asked at the click. The platform closes the
         * screen and sends it under the rules of {@link MenuButtons.MenuButton}. Empty leaves the click to
         * {@link #click}.
         */
        default Optional<MenuButtons.MenuButton> command(int slot) { return Optional.empty(); }
        /** The command of this slot went out; {@link #closed} follows. */
        default void sent(int slot) {}
        /** Advances one tick while open. */
        default void tick() {}
        /** True when each press of a fast double click on one slot counts, as in a server menu. */
        default boolean rapidClicks() { return false; }
        /** A mark drawn over this chest slot, asked every frame. */
        default Optional<SlotDecoration> hint(int slot) { return Optional.empty(); }
        /** Text of a search box above the menu. Empty for no box. */
        default Optional<String> searchText() { return Optional.empty(); }
        /** The player changed the box's text. */
        default void search(String text) {}
        /** Shown in place of the chest while present, with the same search, clicks and commands. */
        default Optional<ItemPages> pages() { return Optional.empty(); }
        /** The tooltip of an item on one of the {@link #pages}, asked when it is pointed at. */
        default Optional<ItemTip> tip(int page, int place) { return Optional.empty(); }
        /** Called once when the screen is dismissed or replaced. */
        void closed();
    }
}
