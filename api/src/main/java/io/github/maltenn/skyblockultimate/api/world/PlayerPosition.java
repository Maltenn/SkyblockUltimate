package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Optional;
import java.util.OptionalDouble;

/** Client-thread position and movement reads. A working hook may have no player during world changes. */
@Experimental
public interface PlayerPosition {
    boolean available();

    Optional<Vec3> feet();

    /** Client yaw in [-180, 180) and pitch in [-90, 90], positive down. */
    @Experimental
    default Optional<Look> look() {
        return Optional.empty();
    }

    /** Movement speed without sprint times 1000, the estimated Speed stat (unverified on Hypixel). */
    @Experimental
    default OptionalDouble walkSpeed() {
        return OptionalDouble.empty();
    }
}
