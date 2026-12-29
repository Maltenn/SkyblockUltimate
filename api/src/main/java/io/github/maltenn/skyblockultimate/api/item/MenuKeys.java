package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.OptionalInt;

/**
 * One key press of the player clicks one slot of the open SkyBlock menu (Marc, 2026-12-28; docs/research/hypixel-rules.md,
 * section 5).
 *
 * <p>A feature only names the slot. There is no method that clicks: the platform asks when the player has really pressed
 * the key, and then left-clicks that slot once, the way the mouse does, so item guards and every other check on clicks
 * see it. A held key does not repeat, and nothing is clicked while the player types, carries an item or moves through the
 * slots by keyboard, or when the slot holds something else by then.
 */
@Experimental
public interface MenuKeys {
    /** The keys a player can set in Controls. */
    @Experimental
    enum Key {
        /** The left arrow, unless the player set another key. */
        PREVIOUS_PAGE,
        /** The right arrow, unless the player set another key. */
        NEXT_PAGE
    }

    @Experimental
    @FunctionalInterface
    interface Answer {
        /**
         * The slot this key stands for in the open menu, or empty. Only a slot that is surely the right one. Called on the
         * client thread while a key press is handled, and it changes nothing.
         */
        OptionalInt slot(Key key, Menu menu);
    }

    /** Whether the platform can hear the keys and click. */
    boolean available();

    /** Hand the result to {@code context.own(...)}. */
    Subscription answer(Id owner, Answer answer);
}
