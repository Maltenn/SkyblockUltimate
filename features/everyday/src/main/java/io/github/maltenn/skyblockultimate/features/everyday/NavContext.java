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
        return prepare(book, island).buttons(menu, matcher);
    }

    Prepared prepare(List<NavButton> book, String island) {
        String here = Islands.id(island);
        var visible = new ArrayList<NavButton>();
        for (var b : book) {
            if (!b.island().isEmpty() && hideCurrentIsland && Islands.id(b.island()).equals(here)) continue;
            if (!b.islands().isEmpty() && b.islands().stream().noneMatch(i -> Islands.id(i).equals(here))
                    || b.hideIslands().stream().anyMatch(i -> Islands.id(i).equals(here))) continue;
            visible.add(b);
            if (visible.size() >= maxButtons) break;
        }
        return new Prepared(visible, markCurrent ? State.CURRENT : State.DISABLED, confirmWarps);
    }

    // Menu contents change frequently. Validate each immutable button once per state, but
    // always check the current menu and live title patterns. Never hold a menu or its slots.
    static final class Prepared {
        private final List<NavButton> visible;
        private final List<MenuButton> normal;
        private final MenuButton[] marked;
        private final State selected;

        Prepared(List<NavButton> visible, State selected, boolean confirmWarps) {
            this.visible = List.copyOf(visible);
            this.selected = selected;
            marked = new MenuButton[visible.size()];
            normal = visible.stream().map(b -> new MenuButton(b.id(), b.label(), b.icon(), b.command(),
                    State.NORMAL, b.confirm() && (b.island().isEmpty() || confirmWarps))).toList();
        }

        List<MenuButton> buttons(Optional<Menu> menu, NavPatterns matcher) {
            if (menu.isEmpty()) return normal;
            var open = menu.get();
            List<MenuButton> result = null;
            for (int i = 0; i < visible.size(); i++) {
                var b = visible.get(i);
                if (!b.currentTypes().contains(open.type()) && !matcher.matches(b.currentKeys(), open.title())) continue;
                if (result == null) result = new ArrayList<>(normal);
                if (marked[i] == null) {
                    marked[i] = new MenuButton(b.id(), b.label(), b.icon(), b.command(), selected, normal.get(i).confirm());
                }
                result.set(i, marked[i]);
            }
            return result == null ? normal : List.copyOf(result);
        }
    }
}
