package io.github.maltenn.skyblockultimate.api.command;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;
import java.util.Objects;

/** The key of {@link FeatureKeyTapped} has been down for half a second. Posted once per press, while it is still down. */
@Experimental
public record FeatureKeyHeld(Id feature) implements Event {
    public FeatureKeyHeld {
        Objects.requireNonNull(feature, "feature");
    }
}
