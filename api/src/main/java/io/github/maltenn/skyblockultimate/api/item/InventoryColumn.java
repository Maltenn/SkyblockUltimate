package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Four slots between the player and the crafting grid of the player's own inventory screen, on SkyBlock only. They are
 * pictures: no item can be put in or taken out. The fourth lies on the off hand's slot, so while something is in the off
 * hand the game's own slot shows and the column is not {@link #available}.
 */
@Experimental
public interface InventoryColumn {
    int SIZE = 4;

    /**
     * One slot, from the top.
     *
     * @param itemId SkyBlock or Minecraft item id, or "" for an empty slot
     * @param rarity colours the slot's floor like that of every other item
     * @param part tooltip and click; a card or slots to outline are not used here
     */
    @Experimental
    record Piece(String itemId, Optional<Rarity> rarity, PanelPart part) {
        public Piece {
            Objects.requireNonNull(itemId, "itemId");
            Objects.requireNonNull(rarity, "rarity");
            Objects.requireNonNull(part, "part");
        }
    }

    /**
     * @param pieces asked when the inventory opens and once a second while it is open. Anything but {@link #SIZE}
     *     pieces shows nothing. The first owner with pieces has the column.
     */
    Subscription show(Id owner, Supplier<List<Piece>> pieces);

    /** Whether the game can draw the column now. */
    default boolean available() { return false; }
}
