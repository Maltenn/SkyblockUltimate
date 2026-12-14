package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;
import java.util.Objects;
import java.util.Optional;

/**
 * A tab-list widget appeared, changed or disappeared. Posted once per changed widget, so a feature
 * that reads commissions is not woken by the player list.
 *
 * @param name the widget name, for example {@code Commissions}
 * @param widget the new content, empty when the widget disappeared
 */
@Experimental
public record TabWidgetChanged(String name, Optional<TabWidget> widget) implements Event {
    public TabWidgetChanged {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(widget, "widget");
    }
}
