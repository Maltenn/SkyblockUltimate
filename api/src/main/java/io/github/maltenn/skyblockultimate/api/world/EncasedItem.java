package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Objects;

/** An item in plain sight inside a see-through block such as ice: the entity id of the stand that shows it, the
 * item's display name, the block's integer corner and its vanilla id. */
@Experimental
public record EncasedItem(int id, String name, Vec3 corner, String block) {
    public EncasedItem {
        Objects.requireNonNull(name);
        Objects.requireNonNull(corner);
        Objects.requireNonNull(block);
    }
}
