package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;
import java.util.Set;

/** Blocks the player can see right now. Client thread only. */
@Experimental
public interface VisibleBlocks {
    /** Matching blocks within 1..8 blocks (clamped) of the eyes with a clear ray to an open
     * face, nearest first, at most 200. Counts include unseen neighbours of any requested id.
     * Empty without a player or when unavailable. */
    default List<VisibleBlock> near(Set<String> blockIds, int radius) { return List.of(); }

    default boolean available() { return false; }
}
