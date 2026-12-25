package io.github.maltenn.skyblockultimate.api.feature;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;
import java.util.Objects;

/**
 * Posted just before the player's {@link GameContext} changes, while the island, area and profile are still
 * the old ones and every feature still runs. For something held back a moment that belongs to this place.
 */
@Experimental
public record GameContextLeaving(GameContext current) implements Event {
    public GameContextLeaving {
        Objects.requireNonNull(current, "current");
    }
}
