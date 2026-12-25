package io.github.maltenn.skyblockultimate.api.hud;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;

/**
 * The HUD service: the one place every on-screen widget is registered, positioned and edited.
 * There is no second position system (docs/architecture.md section 8.4).
 */
@Experimental
public interface Hud {
    /**
     * Shows a widget until the returned handle is closed. Hand it to {@code context.own(...)} so it
     * goes away when the feature deactivates. The widget's saved placement is kept either way.
     *
     * @throws IllegalStateException if a widget with the same id is already shown
     */
    Subscription add(HudWidget widget);

    /** Reports changes to actual visibility, including held and island layouts. */
    default Subscription add(HudWidget widget, java.util.function.Consumer<Boolean> visibility) {
        return add(widget);
    }

    /** Rebuild live and editor content after an external dependency changes. */
    default void invalidate(io.github.maltenn.skyblockultimate.api.Id widget) {}

    /**
     * False once the player switched this card off in the HUD editor, in the layout of this moment. A card that has
     * nothing to show is still on. A card that others draw their part on asks: when it is off, they show on their own.
     */
    default boolean switchedOn(io.github.maltenn.skyblockultimate.api.Id widget) {
        return true;
    }
}
