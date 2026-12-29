package io.github.maltenn.skyblockultimate.api.command;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;
import java.util.Objects;

/**
 * The player tapped the key an add-on brought for this feature: it was let go within half a second. A longer press is
 * {@link FeatureKeyHeld} instead, never both. Client thread, with no screen open, only while the feature is active. Like
 * {@link FeatureKeyPressed} it is for something of our own; nothing here can send to the server.
 */
@Experimental
public record FeatureKeyTapped(Id feature) implements Event {
    public FeatureKeyTapped {
        Objects.requireNonNull(feature, "feature");
    }
}
