package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.Objects;

/**
 * An item on its way from the player's own fishing hook.
 * @param id its entity id, for {@link Shape.Tag}
 */
@Experimental
public record ReeledItem(int id, SkyblockItem item) {
    public ReeledItem {
        Objects.requireNonNull(item, "item");
    }
}
