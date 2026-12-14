package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.ui.Element;

/**
 * Small panels drawn beside an open menu, in the HUD's theme: a chest's value, a list of what a
 * menu holds. The provider is asked again only when the menu's items change, and once a second so
 * prices catch up; returning {@link Element#EMPTY} shows nothing. Panels from several providers are
 * stacked in the order they were added. Hand the result to {@code context.own(...)}.
 */
@Experimental
public interface MenuPanels {
    Subscription add(Id owner, Provider provider);

    @FunctionalInterface
    interface Provider {
        Element panel(MenuContents contents);
    }
}
