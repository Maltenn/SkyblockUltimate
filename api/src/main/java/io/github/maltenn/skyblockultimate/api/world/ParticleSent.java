package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;
import java.util.Objects;

/** A watched server packet on the client thread before random spread, the 32-block limit and
 * particle settings. Includes base position, per-axis spread, count (zero means one particle
 * with velocity) and whether the packet asks to draw at any distance. */
@Experimental
public record ParticleSent(String type, Vec3 position, Vec3 spread, int count, boolean alwaysShow,
                           long atMillis) implements Event {
    public ParticleSent {
        Objects.requireNonNull(type);
        Objects.requireNonNull(position);
        Objects.requireNonNull(spread);
        if (count < 0) throw new IllegalArgumentException("Negative particle count");
    }
}
