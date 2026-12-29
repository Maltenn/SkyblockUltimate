package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.function.BooleanSupplier;

/**
 * The player's second set of keys for the game's own movement and breaking, set in Controls. One key is one action,
 * exactly as long as the player holds it.
 *
 * <p>A feature can only say when the keys count. It cannot press, hold, release or repeat one, and is not told about a
 * press. The platform ends every held key by itself as soon as a screen opens, the window loses focus, the hotbar slot or
 * the item in hand changes, or the last subscription closes. A key held through such an end counts again only after a
 * new press.
 */
@Experimental
public interface ToolKeys {
    /** Whether the game's input can take the keys. Without that they do nothing and every key works as always. */
    boolean available();

    /**
     * Lets the keys count while {@code holding} says that the right tool is in hand. Asked once a tick on the client
     * thread.
     */
    Subscription during(BooleanSupplier holding);
}
