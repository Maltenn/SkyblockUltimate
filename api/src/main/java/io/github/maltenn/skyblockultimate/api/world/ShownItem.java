package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Objects;

/** An item display drawn in the world: entity id, the watched item id it matched and its position. */
@Experimental
public record ShownItem(int id, String item, Vec3 position) {
    public ShownItem {
        Objects.requireNonNull(item);
        Objects.requireNonNull(position);
    }
}
