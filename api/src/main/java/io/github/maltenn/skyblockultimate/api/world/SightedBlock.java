package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Objects;
import java.util.OptionalInt;

/**
 * A block the player has had a clear line to, as it was the last time it was in sight.
 *
 * @param position integer corner
 * @param above vanilla id directly above, {@code minecraft:air} included
 * @param count pickles of a sea pickle (1 to 4) or honey level of a bee nest (0 to 5)
 */
@Experimental
public record SightedBlock(String block, Vec3 position, String above, OptionalInt count) {
    public SightedBlock {
        Objects.requireNonNull(block);
        Objects.requireNonNull(position);
        Objects.requireNonNull(above);
        Objects.requireNonNull(count);
    }
}
