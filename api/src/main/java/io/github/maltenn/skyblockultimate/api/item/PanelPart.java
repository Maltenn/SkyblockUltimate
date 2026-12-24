package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * What a part of a menu panel answers to the pointer.
 *
 * @param tip the item tooltip shown over it
 * @param local a client-only action, mutually exclusive with a command
 * @param click sent once per deliberate left click, under the same rules as every {@link MenuButtons.MenuButton}
 * @param slots the menu's slots it is about, outlined while the pointer is on the part
 * @param card shown beside the menu while the pointer is on the part, like a {@link MenuPanels.HoverProvider}'s
 */
@Experimental
public record PanelPart(Optional<ItemTip> tip, Optional<MenuButtons.MenuButton> click, Optional<Runnable> local,
                        Optional<Card> card, List<Integer> slots) {
    /** Built when the pointer arrives, and once a second while it stays. */
    @Experimental
    @FunctionalInterface
    public interface Card {
        Element show(boolean shiftDown);
    }

    public PanelPart(Optional<ItemTip> tip, Optional<MenuButtons.MenuButton> click, Optional<Runnable> local,
            Optional<Card> card) {
        this(tip, click, local, card, List.of());
    }

    public PanelPart(Optional<ItemTip> tip, Optional<MenuButtons.MenuButton> click, Optional<Runnable> local) {
        this(tip, click, local, Optional.empty());
    }

    /** The same part, pointing at those slots of the menu. */
    public PanelPart at(List<Integer> menuSlots) {
        return new PanelPart(tip, click, local, card, menuSlots);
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
        slots = List.copyOf(slots);
        if (click.isPresent() && local.isPresent()) throw new IllegalArgumentException("Two actions");
    }
}
