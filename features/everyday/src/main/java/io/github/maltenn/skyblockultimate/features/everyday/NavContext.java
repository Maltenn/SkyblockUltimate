package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.State;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

record NavContext(boolean hideCurrentIsland, boolean markCurrent, boolean confirmWarps, long maxButtons) {
    List<MenuButton> buttons(List<NavButton> book, Optional<Menu> menu, String island, NavPatterns matcher) {
        var result = new ArrayList<MenuButton>();
        for (var b : book) {
            boolean warp = !b.island().isEmpty();
            if (warp && hideCurrentIsland && Islands.id(b.island()).equals(Islands.id(island))) continue;
            // Players may write a Hypixel mode (dynamic) or our id (private_island); compare both as ids.
            String here = Islands.id(island);
            if (!b.islands().isEmpty() && b.islands().stream().noneMatch(i -> Islands.id(i).equals(here))
                    || b.hideIslands().stream().anyMatch(i -> Islands.id(i).equals(here))) continue;
            boolean current = menu.filter(m -> b.currentTypes().contains(m.type())
                    || matcher.matches(b.currentKeys(), m.title())).isPresent();
            State state = current ? (markCurrent ? State.CURRENT : State.DISABLED) : State.NORMAL;
            result.add(new MenuButton(b.id(), b.label(), b.icon(), b.command(), state,
                    b.confirm() && (!warp || confirmWarps)));
            if (result.size() >= maxButtons) break;
        }
        return List.copyOf(result);
    }
}
