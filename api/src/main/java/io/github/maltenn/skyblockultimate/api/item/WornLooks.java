package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.ui.WornPiece;
import java.util.Optional;

/** How armor in the open menu looks when worn, for {@code Ui.worn}. Reads only. Client thread. */
@Experimental
public interface WornLooks {
    /** Whether sets can be drawn on the player's model at all. */
    default boolean available() {
        return false;
    }

    /** The item in that slot of the open menu, if it is the SkyBlock item expected there. May be kept while the game runs. */
    default Optional<WornPiece.Look> menuSlot(int slot, String skyblockId) {
        return Optional.empty();
    }
}
