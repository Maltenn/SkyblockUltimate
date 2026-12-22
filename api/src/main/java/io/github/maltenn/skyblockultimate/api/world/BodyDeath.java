package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;

/** Observed death of a watched body. Capture tick is -1 on legacy recordings.
 * Inferred losses can produce MobDied but never this event. */
@Experimental
public record BodyDeath(int id, String type, long tick) implements Event {
    public boolean confirmed() { return true; }
}
