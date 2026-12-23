package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;
import java.util.Objects;
import java.util.Optional;

/**
 * A menu opened, its contents changed, or it closed.
 *
 * @param menu the menu now open, empty when it closed
 * @param reset true when the session discarded the menu without a close packet
 * @param previous the menu before the change, empty when none was open
 */
@Experimental
public record MenuChanged(Optional<Menu> menu, Optional<Menu> previous, boolean reset) implements Event {
    public MenuChanged(Optional<Menu> menu, Optional<Menu> previous) {
        this(menu, previous, false);
    }

    public MenuChanged {
        Objects.requireNonNull(menu, "menu");
        Objects.requireNonNull(previous, "previous");
    }

    /** True when a different menu opened, false when only its contents changed or it closed. */
    public boolean opened() {
        return menu.isPresent() && (previous.isEmpty() || !previous.get().title().equals(menu.get().title()));
    }

    /** True when this is the first time the menu's items arrived. */
    public boolean contentsArrived() {
        return menu.isPresent() && !menu.get().items().isEmpty()
                && (previous.isEmpty() || previous.get().items().isEmpty());
    }
}
