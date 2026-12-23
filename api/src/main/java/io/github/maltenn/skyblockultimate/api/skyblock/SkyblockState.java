package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * What the game currently shows, read into typed form: the store side of the game state (the event
 * side is {@link SidebarChanged}, {@link TabWidgetChanged}, {@link MenuChanged} and
 * {@link ProfileChanged}). Obtain it with {@code context.service(SkyblockState.class)}.
 *
 * <p>Outside SkyBlock the sidebar and tab list read as empty and no menu is open.
 */
@Experimental
public interface SkyblockState {
    /** Current expression including remote corrections and disabled patterns. */
    default Pattern compiled(TextPattern pattern) {
        return pattern.compiled();
    }

    /** Record unexpected game text in the bounded, deduplicated debug report. */
    default void reportUnparsed(String source, String text) {}

    /** Latest official party answer on this connection, if received. */
    default Optional<PartyInfo> party() {
        return Optional.empty();
    }

    Sidebar sidebar();

    TabList tabList();

    /** The open menu, if any. */
    Optional<Menu> menu();

    /**
     * What the item in a slot of the open menu says, its name first and then its lore, as the game
     * wrote it: with colour codes and Hypixel's own symbols. Empty for an empty slot. To keep and
     * show, never to parse; {@link Menu#item} is for that.
     */
    default List<String> menuTooltip(int slot) {
        return List.of();
    }

    /** Plain text of crossed-out spans in this slot's lore, in order. Empty if styles are unavailable. */
    default List<String> struckLore(int slot) {
        return List.of();
    }
}
