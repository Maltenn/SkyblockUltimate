package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.Set;

/**
 * Client-thread drawing and widgets on the player's own inventory screen only.
 * The recipe book changes next time the screen opens or is rebuilt on resize. Never sends
 * anything to the server or changes slots or saved recipe book settings.
 */
@Experimental
public interface InventoryParts {
    @Experimental
    enum Part {
        RECIPE_BOOK,
        /**
         * The 2x2 crafting grid with its result, arrow and title. Its slots take no click, key or tooltip while hidden.
         * It is shown while anything lies in it and while the recipe book is open, and changes at once.
         */
        CRAFTING_GRID
    }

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
