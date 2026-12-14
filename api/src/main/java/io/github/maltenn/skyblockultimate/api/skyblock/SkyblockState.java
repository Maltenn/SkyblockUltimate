package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Optional;

/**
 * What the game currently shows, read into typed form: the store side of the game state (the event
 * side is {@link SidebarChanged}, {@link TabWidgetChanged}, {@link MenuChanged} and
 * {@link ProfileChanged}). Obtain it with {@code context.service(SkyblockState.class)}.
 *
 * <p>Outside SkyBlock the sidebar and tab list read as empty and no menu is open.
 */
@Experimental
public interface SkyblockState {
    Sidebar sidebar();

    TabList tabList();

    /** The open menu, if any. */
    Optional<Menu> menu();
}
