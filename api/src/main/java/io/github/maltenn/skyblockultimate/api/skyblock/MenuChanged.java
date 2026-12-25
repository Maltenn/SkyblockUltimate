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

    /**
     * True when items arrived that the menu did not have before. Read what a menu says once on this:
     * it is not true for a menu that only rewrites its lore. It can be true twice for one menu, as
     * Hypixel sends some slot by slot and the last ones come a tick later, or a clicked icon goes away
     * and comes back. So a reader takes the menu as it is now and announces nothing twice.
     */
    public boolean contentsArrived() {
        return menu.isPresent() && !menu.get().items().isEmpty()
                && (opened() || previous.get().items().size() < menu.get().items().size());
    }
}
