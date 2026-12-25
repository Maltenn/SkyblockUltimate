package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * Text and highlights over item slots while a menu is open, in the menu's slots and the player's
 * inventory below it. Providers run on the client thread for each visible SkyBlock item every
 * frame; results are cached per item, so a provider is called again only when the item or the
 * menu changes. When several providers decorate one slot, the first added wins. Hand the result to
 * {@code context.own(...)}.
 */
@Experimental
public interface SlotOverlays {
    /**
     * Asked first every frame for player slots 0..35 in any container (INVENTORY) and
     * on the HUD (HOTBAR), including empty slots. First answer wins. Uncached, so use
     * a constant-time lookup.
     */
    @Experimental
    default Subscription addPlayerSlots(Id owner, PlayerSlotProvider provider) {
        return () -> { };
    }

    @Experimental
    @FunctionalInterface
    interface PlayerSlotProvider {
        Optional<SlotDecoration> decorate(int slot, Optional<SkyblockItem> item, SlotSurface surface);
    }

    /**
     * A colour (0xAARRGGBB) laid over a player inventory slot 0..35 holding a SkyBlock item
     * while a menu is open, drawn after that slot's decoration so it never replaces another mark.
     * Asked every frame, uncached: answer in constant time. First non-empty answer wins.
     */
    @Experimental
    default Subscription addPlayerSlotTints(Id owner, PlayerTintProvider provider) {
        return () -> { };
    }

    @Experimental
    @FunctionalInterface
    interface PlayerTintProvider {
        OptionalInt tint(int slot, SkyblockItem item, Menu menu);
    }

    /** Menu slots including empty cells. Return a cached mark in constant time. */
    @Experimental
    default Subscription addGuides(Id owner, GuideProvider provider) { return () -> { }; }

    @Experimental
    @FunctionalInterface
    interface GuideProvider {
        Optional<Guide> guide(int slot, Menu menu);
    }

    /** A dim catalogue picture (small on occupied slots, blank to omit) and a slot mark. */
    @Experimental
    record Guide(String picture, SlotDecoration mark) {}

    /** The corner every main text is drawn in. Bottom right unless a feature says otherwise. */
    default void textCorner(SlotCorner corner) { }

    /**
     * Every mark of this owner follows the player's slot labels key. A hidden one leaves its slot to the
     * other features, whose marks always show.
     */
    @Experimental
    default Subscription followLabelKey(Id owner, SlotLabelKey mode) {
        return () -> { };
    }

    Subscription add(Id owner, Provider provider);

    /**
     * Slot-aware decorations for the menu's own slots only, excluding player inventory.
     * Asked before add and addIcons for each slot. First answer wins, except that a
     * {@link SlotDecoration#cornerOnly() corner alone} is added to another feature's answer whichever came first.
     */
    @Experimental
    default Subscription addMenuSlots(Id owner, MenuSlotProvider provider) {
        return () -> { };
    }

    @Experimental
    @FunctionalInterface
    interface MenuSlotProvider {
        Optional<SlotDecoration> decorate(MenuItem item, Menu menu);
    }

    /**
     * Draws an earlier content of a menu slot in place of its picture, such as a card that was turned
     * face down again. Pictures only: the real stack, its tooltip and every click stay as they are.
     */
    @Experimental
    default Subscription addMenuPictures(Id owner, MenuPictureProvider provider) {
        return () -> { };
    }

    /** Asked for every slot of the open menu in every frame, uncached: answer in constant time. */
    @Experimental
    @FunctionalInterface
    interface MenuPictureProvider {
        /** What this slot held earlier while this menu was open, or empty for its real picture. */
        Optional<MenuItem> picture(MenuItem now, Menu menu);
    }

    /** Safety indicators take precedence over ordinary slot text. */
    default Subscription addFirst(Id owner, Provider provider) {
        return add(owner, provider);
    }

    /** Draws behind the stack independently of text and bars. First answer wins. */
    default Subscription addBackground(Id owner, BackgroundProvider provider) {
        return () -> { };
    }

    /** Chooses a background per snapshot and surface on the client thread. */
    @Experimental
    @FunctionalInterface
    interface BackgroundProvider {
        Optional<SlotBackground> background(SkyblockItem item, SlotSurface surface);
    }

    /** Replaces vanilla durability wherever the stack is drawn, including the hotbar. First answer wins. */
    Subscription addBar(Id owner, BarProvider provider);

    /**
     * A bar that moves with time, such as a recovering ability. Asked once per frame for each drawn
     * stack, uncached, and drawn finer than one GUI pixel. It wins over {@link #addBar}; the first
     * answer wins. Answer in constant time, and keep it registered only while something moves.
     */
    @Experimental
    default Subscription addMovingBar(Id owner, BarProvider provider) {
        return addBar(owner, provider);
    }

    /**
     * Asks the {@link #add} and {@link #addFirst} providers again in the next frame instead of up to
     * a second later. Call it when a shown text changes, not every tick.
     */
    @Experimental
    default void refreshMarks() {
    }

    @Experimental
    @FunctionalInterface
    interface BarProvider {
        Optional<ItemBar> bar(SkyblockItem item);
    }

    /**
     * Decorates menu icons that are not SkyBlock items (skills in Your Skills, collections, buttons),
     * by their name and lore without colour codes. Only asked while a known menu is open.
     */
    default Subscription addIcons(Id owner, IconProvider provider) {
        return () -> { };
    }

    @FunctionalInterface
    interface IconProvider {
        Optional<SlotDecoration> decorate(String name, java.util.List<String> lore, Menu menu);
    }

    @FunctionalInterface
    interface Provider {
        /**
         * @param menu the open menu, empty in the player's own inventory screen
         */
        Optional<SlotDecoration> decorate(SkyblockItem item, Optional<Menu> menu);
    }
}
