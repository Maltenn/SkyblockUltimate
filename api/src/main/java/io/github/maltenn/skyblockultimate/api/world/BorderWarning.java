package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;

/**
 * Raw world-border warning settings sent by the server. A full reset sets initialize to true.
 * A delay-only update sets it to false and omits the distance (warningBlocks is -1).
 */
@Experimental
public record BorderWarning(boolean initialize, int warningTime, int warningBlocks, long atMillis) implements Event {
}
