package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.Optional;

/**
 * Text and highlights over item slots while a menu is open, in the menu's slots and the player's
 * inventory below it. Providers run on the client thread for each visible SkyBlock item every
 * frame; results are cached per item, so a provider is called again only when the item or the
 * menu changes. When several providers decorate one slot, the first added wins. Hand the result to
 * {@code context.own(...)}.
 */
@Experimental
public interface SlotOverlays {
    Subscription add(Id owner, Provider provider);

    @FunctionalInterface
    interface Provider {
        /**
         * @param menu the open menu, empty in the player's own inventory screen
         */
        Optional<SlotDecoration> decorate(SkyblockItem item, Optional<Menu> menu);
    }
}
