package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;
import java.util.Objects;
import java.util.Optional;

/**
 * The SkyBlock profile became known or switched.
 *
 * @param previous the profile name before, empty for the first one after joining
 * @param current the profile name, for example {@code Banana}
 */
@Experimental
public record ProfileChanged(Optional<String> previous, String current) implements Event {
    public ProfileChanged {
        Objects.requireNonNull(previous, "previous");
        Objects.requireNonNull(current, "current");
    }
}
