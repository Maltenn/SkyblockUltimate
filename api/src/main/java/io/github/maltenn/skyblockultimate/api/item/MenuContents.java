package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * What an open menu holds.
 *
 * @param menu the menu as the game-state reader saw it, empty in the player's own inventory
 * @param items the SkyBlock items in the menu's own slots (not the player's inventory), in slot order
 */
@Experimental
public record MenuContents(Optional<Menu> menu, List<SkyblockItem> items) {
    public MenuContents {
        Objects.requireNonNull(menu, "menu");
        items = List.copyOf(items);
    }
}
