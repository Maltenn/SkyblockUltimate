package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/**
 * Vanilla block id at its lowest corner (placed) or its holder's feet (entity id present).
 *
 * @param yaw where the holder of a carried block faces, in client degrees, if known
 */
@Experimental
public record BlockSeen(String block, Vec3 position, Holder holder, OptionalInt entity, OptionalDouble yaw) {
    public BlockSeen(String block, Vec3 position, Holder holder, OptionalInt entity) {
        this(block, position, holder, entity, OptionalDouble.empty());
    }

    @Experimental
    public enum Holder { PLACED, WORN, CARRIED }
}
