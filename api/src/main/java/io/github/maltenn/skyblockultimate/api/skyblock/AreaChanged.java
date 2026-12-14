package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;
import java.util.Objects;
import java.util.Optional;

/**
 * The player moved to another area inside an island (for example from Village to Farm).
 *
 * @param previous empty for the first area seen after joining an island
 */
@Experimental
public record AreaChanged(Optional<String> previous, String current) implements Event {
    public AreaChanged {
        Objects.requireNonNull(previous, "previous");
        Objects.requireNonNull(current, "current");
    }
}
