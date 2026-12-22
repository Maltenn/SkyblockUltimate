package io.github.maltenn.skyblockultimate.api.command;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import java.util.List;
import java.util.function.Consumer;

/**
 * Lists player-chosen shortcuts, never sends them. Only the platform may send one command
 * per deliberate release or selection through the shared gate. Current and disabled slices are inert.
 */
@Experimental
public interface RadialMenus {
    /** Contributes slices in registration order until unsubscribed. */
    Subscription add(Id owner, Provider provider);
    /** Observes successful player selections until unsubscribed. */
    Subscription onUsed(Id owner, Consumer<MenuButton> listener);
    /** Signals that a previously opened list is stale. */
    void invalidate();

    /** Supplies player shortcuts without performing actions. */
    @Experimental
    @FunctionalInterface
    interface Provider {
        /** At most eight slices for the current place, requested on the client thread at open. */
        List<MenuButton> slices();
    }
}
