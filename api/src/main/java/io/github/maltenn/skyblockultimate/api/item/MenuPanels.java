package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import java.util.Optional;

/**
 * Small panels drawn beside an open menu, in the HUD's theme: a chest's value, a list of what a
 * menu holds. The provider is asked again only when the menu's items change, and once a second so
 * prices catch up; returning {@link Element#EMPTY} shows nothing. Panels from several providers are
 * stacked in the order they were added. Hand the result to {@code context.own(...)}.
 */
@Experimental
public interface MenuPanels {
    Subscription add(Id owner, Provider provider);

    /** Rebuild on the next draw, for example after a local recipe selection. */
    @Experimental
    default void refresh() {}

    /** A panel whose parts answer to the pointer, also beside the player's own inventory. */
    @Experimental
    default Subscription add(Id owner, Provider provider, PartProvider parts) {
        return add(owner, provider);
    }

    @Experimental
    @FunctionalInterface
    interface PartProvider {
        /**
         * Asked once after each rebuild for the elements of the provider's own panel, a card before
         * its rows; an answer covers everything inside that element. Compare by identity with the
         * elements you built.
         */
        Optional<PanelPart> part(Element element);
    }

    /** A card beside the menu for its own hovered slots. The first non-empty answer wins. */
    @Experimental
    default Subscription addHover(Id owner, HoverProvider provider) { return () -> { }; }

    /** Supplies a single contextual panel without replacing the item's tooltip. */
    @Experimental
    @FunctionalInterface
    interface HoverProvider {
        /** Element.EMPTY for nothing. Runs on the client thread. Read cached state only. */
        Element panel(Menu menu, MenuItem hovered, boolean shiftDown);
    }

    @FunctionalInterface
    interface Provider {
        Element panel(MenuContents contents);
    }
}
