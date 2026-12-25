package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.Objects;

/**
 * A dropped SkyBlock item. The game does not say whose it is.
 * @param id its entity id
 */
@Experimental
public record GroundItem(int id, SkyblockItem item, Vec3 position) {
    public GroundItem {
        Objects.requireNonNull(item, "item");
        Objects.requireNonNull(position, "position");
    }
}
