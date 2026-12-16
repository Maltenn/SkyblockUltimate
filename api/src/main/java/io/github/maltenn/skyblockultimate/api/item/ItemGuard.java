package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.Optional;

/**
 * Stops the player's own risky actions on valuable items, locally: the action is simply not sent,
 * nothing is done on the player's behalf (docs/research/hypixel-rules.md). Repeating the same
 * action on the same item within {@link #CONFIRM_SECONDS} lets it through, so a guard never
 * traps an item. Guards run on the client thread and must be quick. Hand the result to
 * {@code context.own(...)}.
 */
@Experimental
public interface ItemGuard {
    int CONFIRM_SECONDS = 3;

    Subscription add(Id owner, Guard guard);

    /** What the player is about to do. */
    @Experimental
    enum Action {
        /** Drop the item: the drop key, or throwing it out of a menu. */
        DROP,
        /** Sell one stack or an inventory to an NPC. */
        SELL,
        /** Put into salvage or confirm salvage. */
        SALVAGE,
        /** Offer to another player. */
        TRADE
    }

    @FunctionalInterface
    interface Guard {
        /** Why this action should be stopped, shown to the player; empty to allow it. */
        Optional<String> reason(SkyblockItem item, Action action);

        /**
         * Called once per stopped input with the stacks this guard protected, in slot order.
         * Return a callback to reverse provisional savings if the player confirms that exact
         * input within the window. Never retain game objects here.
         */
        default Runnable blocked(java.util.List<SkyblockItem> items, Action action) {
            return () -> { };
        }
    }
}
