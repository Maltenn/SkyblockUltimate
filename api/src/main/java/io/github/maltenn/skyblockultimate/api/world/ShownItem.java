package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Objects;

/**
 * An item display drawn in the world: entity id, the watched item id it matched, its position and the ticks
 * the server takes to glide it to a new place (0 for a display that jumps or stands still).
 */
@Experimental
public record ShownItem(int id, String item, Vec3 position, long glide) {
    public ShownItem(int id, String item, Vec3 position) {
        this(id, item, position, 0);
    }

    public ShownItem {
        Objects.requireNonNull(item);
        Objects.requireNonNull(position);
    }
}
