package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;
import java.util.Objects;

/**
 * An item's tooltip from what a feature remembers of it. The platform draws it like the tooltip of a
 * real item, without prices, since the upgrades on it are not part of what is remembered.
 *
 * @param itemId SkyBlock or Minecraft item id for the picture; another one after a bar
 *     ({@code NEW_SWORD|minecraft:iron_sword}) stands in while the first is not known
 * @param name display name, colour codes allowed
 * @param lore lore lines, colour codes allowed; lines without one are drawn grey
 */
@Experimental
public record ItemTip(String itemId, String name, List<String> lore) {
    public ItemTip {
        Objects.requireNonNull(itemId, "itemId");
        Objects.requireNonNull(name, "name");
        lore = List.copyOf(lore);
    }
}
