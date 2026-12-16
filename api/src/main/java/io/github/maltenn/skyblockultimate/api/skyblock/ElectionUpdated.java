package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;
import java.util.Optional;

/** Posted on the client thread when the election changes, including expiry at handover. */
@Experimental
public record ElectionUpdated(Optional<Election.Snapshot> snapshot) implements Event {}
