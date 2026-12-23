package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;

final class TerminalMenu {
    enum Kind { STARTS_WITH }

    /**
     * Defensive strip of formatting and symbols before an item name. Odin StartsWithHandler.kt and Skyblocker
     * StartsWithTerminal.java read the plain hover name with no prefix, so this should be a no-op live.
     * Source: no reference; UNVERIFIED
     */
    static final TextPattern PREFIX = TextPattern.of("menu.dungeon.terminal_prefix",
            "^(?:§.|[^\\p{L}])*", "§a✪ ");

    /**
     * Items that always render with a glint, so a glint on them does not mean "already clicked".
     * Source: Odin StartsWithHandler.kt (items with a glint override, plus the golden apple).
     */
    static final Set<String> NATIVE_GLINT = Set.of("minecraft:enchanted_golden_apple", "minecraft:golden_apple",
            "minecraft:experience_bottle", "minecraft:enchanted_book", "minecraft:written_book",
            "minecraft:nether_star", "minecraft:end_crystal", "minecraft:debug_stick");

    private TerminalMenu() {
    }

    static Optional<Kind> kind(Menu menu) {
        return switch (menu.type()) {
            case "terminal_starts_with" -> Optional.of(Kind.STARTS_WITH);
            default -> Optional.empty();
        };
    }

    static List<MenuItem> inner(Menu menu) {
        int rows = menu.slots() / 9;
        return menu.items().stream().filter(item -> {
            int row = item.slot() / 9;
            int column = item.slot() % 9;
            return row > 0 && row < rows - 1 && column > 0 && column < 8;
        }).toList();
    }

    /** A glint that marks a clicked item, not one the item always has. */
    static boolean clicked(MenuItem item) {
        return item.glint() && !NATIVE_GLINT.contains(item.itemId());
    }

    static String clean(String name) {
        return clean(name, PREFIX.compiled().matcher(""));
    }

    /** For a page of names: {@code prefix} is one matcher of {@link #PREFIX} for all of them. */
    static String clean(String name, Matcher prefix) {
        if (!prefix.reset(name).find() || prefix.end() == prefix.start()) return name;
        return prefix.start() == 0 ? name.substring(prefix.end())
                : name.substring(0, prefix.start()) + name.substring(prefix.end());
    }
}
