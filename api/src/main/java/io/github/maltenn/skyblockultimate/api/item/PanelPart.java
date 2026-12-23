package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import java.util.Objects;
import java.util.Optional;

/**
 * What a part of a menu panel answers to the pointer.
 *
 * @param tip the item tooltip shown over it
 * @param local a client-only action, mutually exclusive with a command
 * @param click sent once per deliberate left click, under the same rules as every {@link MenuButtons.MenuButton}
 * @param card shown beside the menu while the pointer is on the part, like a {@link MenuPanels.HoverProvider}'s
 */
@Experimental
public record PanelPart(Optional<ItemTip> tip, Optional<MenuButtons.MenuButton> click, Optional<Runnable> local,
                        Optional<Card> card) {
    /** Built when the pointer arrives, and once a second while it stays. */
    @Experimental
    @FunctionalInterface
    public interface Card {
        Element show(boolean shiftDown);
    }

    public PanelPart(Optional<ItemTip> tip, Optional<MenuButtons.MenuButton> click, Optional<Runnable> local) {
        this(tip, click, local, Optional.empty());
    }

    /** Only shows a card. */
    public static PanelPart card(Card card) {
        return new PanelPart(Optional.empty(), Optional.empty(), Optional.empty(), Optional.of(card));
    }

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
        Objects.requireNonNull(card, "card");
        if (click.isPresent() && local.isPresent()) throw new IllegalArgumentException("Two actions");
    }
}
