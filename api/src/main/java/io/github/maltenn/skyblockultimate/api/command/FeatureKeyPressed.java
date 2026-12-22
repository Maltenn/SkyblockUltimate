package io.github.maltenn.skyblockultimate.api.command;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;
import java.util.Objects;

/**
 * The player pressed the key of this feature (Controls, Skyblock Ultimate; unbound by default). Posted
 * once per press on the client thread, with no screen open, and only while the feature is active. It is
 * for showing or hiding something of our own; nothing here can send to the server.
 */
@Experimental
public record FeatureKeyPressed(Id feature) implements Event {
    public FeatureKeyPressed {
        Objects.requireNonNull(feature, "feature");
    }
}
