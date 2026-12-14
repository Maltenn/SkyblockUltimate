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
}
