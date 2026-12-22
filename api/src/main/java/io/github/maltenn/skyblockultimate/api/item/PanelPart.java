package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Objects;
import java.util.Optional;

/**
 * What a part of a menu panel answers to the pointer.
 *
 * @param tip the item tooltip shown over it
 * @param click sent once per deliberate left click, under the same rules as every {@link MenuButtons.MenuButton}
 */
@Experimental
public record PanelPart(Optional<ItemTip> tip, Optional<MenuButtons.MenuButton> click) {
    public PanelPart {
        Objects.requireNonNull(tip, "tip");
        Objects.requireNonNull(click, "click");
    }
}
