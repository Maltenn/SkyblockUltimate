package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;

/**
 * Client-thread positioning of oversized game tooltips. Only axes larger than the screen
 * move, bounded by the first and last visible edges. A fitting tooltip keeps the game's
 * position and leaves wheel and keys to the screen. Changing items or leaving the tooltip
 * resets its position. Never changes appearance or sends anything to the server.
 */
@Experimental
public interface TooltipScroll {
    /** True while the platform hooks are installed and healthy. */
    boolean available();

    /** Start at the top and allow scrolling. The newest open subscription wins.
     * Closing it restores the previous rules, or turns scrolling off if none remain. */
    Subscription allow(Rules rules);

    /** Wheel step in GUI pixels per notch and whether to handle the wheel in chat. */
    @Experimental
    record Rules(int step, boolean inChat) {
        public Rules {
            step = Math.clamp(step, 5, 60);
        }
    }
}
