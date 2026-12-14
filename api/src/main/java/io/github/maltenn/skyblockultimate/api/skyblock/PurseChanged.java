package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;

/**
 * The purse changed while on SkyBlock. Not posted for the first reading after joining, because
 * that is not a gain or a loss.
 */
@Experimental
public record PurseChanged(long previous, long current) implements Event {
    /** Positive for coins gained, negative for coins spent or lost. */
    public long difference() {
        return current - previous;
    }
}
