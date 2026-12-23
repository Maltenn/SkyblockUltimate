package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;

/** One observation per local right-click on a placed block at its integer corner, with any
 * held item or an empty hand. Server acceptance is unknown. */
@Experimental
public record BlockUsed(String block, Vec3 position, long atMillis,
                        java.util.Optional<Vec3> otherHalf) implements Event {
    public BlockUsed(String block, Vec3 position, long atMillis) {
        this(block, position, atMillis, java.util.Optional.empty());
    }
}
