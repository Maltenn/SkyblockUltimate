package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Objects;

/** A frame's vanilla item id, clockwise eighth turns (0..7), integer occupied block and
 * outward face (north, south, east, west, up or down) at the latest entity read. */
@Experimental
public record FramedItem(int id, String item, int rotation, Vec3 block, String facing) {
    public FramedItem {
        Objects.requireNonNull(item);
        Objects.requireNonNull(block);
        Objects.requireNonNull(facing);
        rotation &= 7;
    }
}
