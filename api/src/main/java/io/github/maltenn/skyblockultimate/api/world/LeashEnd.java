package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Objects;

/** The far end of a leash that the player holds, as the vanilla client draws it. */
@Experimental
public record LeashEnd(int id, Vec3 position) {
    public LeashEnd {
        Objects.requireNonNull(position, "position");
    }
}
