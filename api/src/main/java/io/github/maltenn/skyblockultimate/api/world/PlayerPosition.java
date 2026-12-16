package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Optional;

/** Client-thread feet coordinates. A working hook may have no player during world changes. */
@Experimental
public interface PlayerPosition {
    boolean available();

    Optional<Vec3> feet();
}
