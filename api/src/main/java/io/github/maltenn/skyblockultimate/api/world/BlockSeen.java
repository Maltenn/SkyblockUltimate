package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.OptionalInt;

/** Vanilla block id at its lowest corner (placed) or its holder's feet (entity id present). */
@Experimental
public record BlockSeen(String block, Vec3 position, Holder holder, OptionalInt entity) {
    @Experimental
    public enum Holder { PLACED, WORN, CARRIED }
}
