package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.Set;

/**
 * Client-thread drawing and widgets on the player's own inventory screen only.
 * Changes apply next time the screen opens or is rebuilt on resize. Never sends
 * anything to the server or changes slots or saved recipe book settings.
 */
@Experimental
public interface InventoryParts {
    @Experimental
    enum Part { RECIPE_BOOK }

    /** Hide the union of all open handles' parts. */
    Handle hide(Set<Part> parts);

    /** Whether the platform can hide this part. */
    default boolean available(Part part) { return false; }

    @Experimental
    interface Handle extends Subscription {
        /** Replace this handle's parts. Closing withdraws the request. */
        void set(Set<Part> parts);
    }
}
