package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Objects;
import java.util.OptionalLong;

/** Unnamed, visible armour stand whose head slot holds a SkyBlock item with this id.
 * {@code inSight}: a part of the body had nothing solid between it and the player's eyes at the latest read. Ice, glass and
 * the blocks the stand is sunk into do not count.
 * Age counts client ticks. */
@Experimental
public record WornItem(int id, String item, Vec3 position, boolean inSight, OptionalLong ageTicks) {
    public WornItem {
        Objects.requireNonNull(item);
        Objects.requireNonNull(position);
        Objects.requireNonNull(ageTicks);
    }
}
