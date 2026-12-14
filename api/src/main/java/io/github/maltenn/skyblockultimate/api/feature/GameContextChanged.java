package io.github.maltenn.skyblockultimate.api.feature;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;
import java.util.Objects;

/**
 * Posted after the player's {@link GameContext} changed (joined Hypixel, warped to another
 * island, left). Feature activation already follows the context; this event is for features that
 * show or reset something when it happens.
 */
@Experimental
public record GameContextChanged(GameContext previous, GameContext current) implements Event {
    public GameContextChanged {
        Objects.requireNonNull(previous, "previous");
        Objects.requireNonNull(current, "current");
    }
}
