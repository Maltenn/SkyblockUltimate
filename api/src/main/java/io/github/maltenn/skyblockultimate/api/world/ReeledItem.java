package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.Objects;

/**
 * An item on its way from the player's own fishing hook.
 * Coins come out of the water as a head without SkyBlock data. They have the item id {@link #COINS}, count 1 and no
 * lore, as the head does not say how many they are.
 * @param id its entity id, for {@link Shape.Tag}
 */
@Experimental
public record ReeledItem(int id, SkyblockItem item) {
    /** The item id of reeled-in coins. */
    @Experimental
    public static final String COINS = "COINS";

    public ReeledItem {
        Objects.requireNonNull(item, "item");
    }
}
