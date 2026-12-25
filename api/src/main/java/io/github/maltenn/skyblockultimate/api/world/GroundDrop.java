package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.Objects;

/** An item lying on the ground: its entity id, the whole stack and where it is now. */
@Experimental
public record GroundDrop(int id, SkyblockItem item, Vec3 position) {
    public GroundDrop {
        Objects.requireNonNull(item);
        Objects.requireNonNull(position);
    }
}
