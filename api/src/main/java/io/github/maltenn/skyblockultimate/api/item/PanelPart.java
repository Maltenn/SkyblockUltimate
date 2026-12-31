package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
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
 * @param press an item of the open menu that a left click on the part clicks instead, once and only from inside that
 *     click (docs/research/hypixel-rules.md, section 5). Nothing happens when the menu no longer shows exactly this item.
 *     Only for features rated {@code GREY}
 * @param card shown beside the menu while the pointer is on the part, like a {@link MenuPanels.HoverProvider}'s
 */
@Experimental
public record PanelPart(Optional<ItemTip> tip, Optional<MenuButtons.MenuButton> click, Optional<Runnable> local,
                        Optional<Card> card, List<Integer> slots, Optional<MenuItem> press) {
    /** Built when the pointer arrives, and once a second while it stays. */
    @Experimental
    @FunctionalInterface
    public interface Card {
        Element show(boolean shiftDown);
    }

    public PanelPart(Optional<ItemTip> tip, Optional<MenuButtons.MenuButton> click, Optional<Runnable> local,
            Optional<Card> card, List<Integer> slots) {
        this(tip, click, local, card, slots, Optional.empty());
    }

    /** One left click of the player on the part is one left click on that item of the open menu. */
    public static PanelPart press(ItemTip tip, MenuItem item) {
        return new PanelPart(Optional.of(tip), Optional.empty(), Optional.empty(), Optional.empty(), List.of(item.slot()),
                Optional.of(item));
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
        return new PanelPart(tip, click, local, card, menuSlots, press);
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
        Objects.requireNonNull(press, "press");
        int actions = (click.isPresent() ? 1 : 0) + (local.isPresent() ? 1 : 0) + (press.isPresent() ? 1 : 0);
        if (actions > 1) throw new IllegalArgumentException("Two actions");
    }
}
