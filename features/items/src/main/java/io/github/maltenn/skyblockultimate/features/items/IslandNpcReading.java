package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.api.item.IslandNpcPatterns.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Which slots of the Island NPCs menu hold an NPC that can be placed and stands nowhere yet. */
final class IslandNpcReading {
    static final String MENU = "island_npcs";

    private IslandNpcReading() {}

    static Set<Integer> unplaced(Menu menu) {
        if (!menu.type().equals(MENU)) return Set.of();
        var slots = new HashSet<Integer>();
        for (var item : menu.items()) if (unplaced(item.lore())) slots.add(item.slot());
        return Set.copyOf(slots);
    }

    static boolean unplaced(List<String> lore) {
        String end = "";
        for (String raw : lore) {
            String line = raw.strip();
            if (matches(LOCATION, line)) return false;
            if (!line.isEmpty()) end = line;
        }
        return matches(SET, end) || matches(SPAWN, end);
    }

    private static boolean matches(TextPattern pattern, String line) {
        return pattern.compiled().matcher(line).matches();
    }
}
