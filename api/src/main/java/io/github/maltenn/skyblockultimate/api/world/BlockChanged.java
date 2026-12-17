package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;

/** Server-sent change between distinct vanilla block ids on the client thread. Only changes
 * watched via {@link BlockChanges} are posted. Position is the integer block corner. Chunk loads
 * and state-only changes such as powering a button are excluded. */
@Experimental
public record BlockChanged(String from, String to, Vec3 position, long atMillis) implements Event {}
