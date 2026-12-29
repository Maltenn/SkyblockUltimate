package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.Optional;

/**
 * Stops the player's own risky actions on valuable items, locally: the action is simply not sent,
 * nothing is done on the player's behalf (docs/research/hypixel-rules.md). Repeating the same
 * action on the same item within {@link #CONFIRM_SECONDS} lets it through, so a guard never
 * traps an item. That yes then holds for a while, so the same item is not asked about again by the
 * next press or by the button that completes the sale. Guards run on the client thread and must be quick. Hand the result to
 * {@code context.own(...)}.
 */
@Experimental
public interface ItemGuard {
    int NO_SLOT = -1;
    int CONFIRM_SECONDS = 3;
    /** Id for a menu icon without a SkyBlock id. Guards should look up its price by name. */
    String MENU_ICON_ID = "SBU_MENU_ICON";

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
        TRADE,
        /** Craft from a quick-craft suggestion. */
        CRAFT,
        /** Right-click use of the held item, on air or on a block (eat, drink, consume). */
        USE,
        /** Pickup, shift-click, number/offhand swap or double-click gather in any screen, only with a player slot. */
        MOVE,
        /** Click (pickup, shift-click or number-key swap) on an item in a menu's own slots, in a menu no other action covers. */
        MENU,
        /** Right-click with the held item on an empty item frame, which takes it out of the hand. */
        FRAME,
        /** Close the open menu by key. Asked for each item in the menu's own slots. */
        CLOSE
    }

    /** How a menu icon is clicked. Hypixel gives some icons another meaning for each. */
    @Experimental
    enum Press { LEFT, RIGHT, SHIFT, OTHER }

    @FunctionalInterface
    interface Guard {
        /** Why this action should be stopped, shown to the player; empty to allow it. */
        Optional<String> reason(SkyblockItem item, Action action);

        /** Player slot 0..35 (hotbar 0..8), or NO_SLOT for menu stacks and everything else. */
        default Optional<String> reason(SkyblockItem item, Action action, int slot) {
            return reason(item, action);
        }

        /** For {@link Action#MENU}: the same question, knowing how the icon is clicked. */
        default Optional<String> reason(SkyblockItem item, Action action, int slot, Press press) {
            return reason(item, action, slot);
        }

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
