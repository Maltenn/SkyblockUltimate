package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.State;
import java.util.Set;

record NavButton(String id, String label, String icon, String command, boolean confirm,
                 Set<String> currentTypes, Set<String> currentKeys, String island,
                 Set<String> islands, Set<String> hideIslands) {
    NavButton {
        command = new MenuButton(id, label, icon, command, State.NORMAL, confirm).command();
        currentTypes = copy(currentTypes);
        currentKeys = copy(currentKeys);
        islands = copy(islands);
        hideIslands = copy(hideIslands);
        island = island == null ? "" : island;
    }

    private static Set<String> copy(Set<String> values) {
        return values == null ? Set.of() : Set.copyOf(values);
    }
}
