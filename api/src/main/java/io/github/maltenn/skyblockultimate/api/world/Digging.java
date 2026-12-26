package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Objects;

/**
 * The block the player's own game is breaking right now, with the mining key down.
 *
 * @param sinceMillis when the game began with this block, on the clock of the PC
 */
@Experimental
public record Digging(TargetBlock target, long sinceMillis) {
    public Digging {
        Objects.requireNonNull(target, "target");
    }
}
