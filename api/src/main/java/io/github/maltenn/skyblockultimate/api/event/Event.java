package io.github.maltenn.skyblockultimate.api.event;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/**
 * Marker for everything sent over the event bus.
 *
 * <p>Events are immutable (use records), are created only by the code that owns them, and cannot
 * be cancelled or modified. Changing what the player sees goes through a pipeline instead
 * (docs/architecture.md section 5.3).
 */
@Experimental
public interface Event {
}
