package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Objects;
import java.util.Optional;

/**
 * What a part of a menu panel answers to the pointer.
 *
 * @param tip the item tooltip shown over it
 * @param local a client-only action, mutually exclusive with a command
 * @param click sent once per deliberate left click, under the same rules as every {@link MenuButtons.MenuButton}
 */
@Experimental
public record PanelPart(Optional<ItemTip> tip, Optional<MenuButtons.MenuButton> click, Optional<Runnable> local) {
    public PanelPart(Optional<ItemTip> tip, Optional<MenuButtons.MenuButton> click) {
        this(tip, click, Optional.empty());
    }

    /** Client-only left click, independent of the command sender. */
    public static PanelPart local(Runnable action) {
        return new PanelPart(Optional.empty(), Optional.empty(), Optional.of(action));
    }

    public PanelPart {
        Objects.requireNonNull(tip, "tip");
        Objects.requireNonNull(click, "click");
        Objects.requireNonNull(local, "local");
        if (click.isPresent() && local.isPresent()) throw new IllegalArgumentException("Two actions");
    }
}
