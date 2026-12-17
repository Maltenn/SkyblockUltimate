package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

final class TerminalMenu {
    enum Kind { STARTS_WITH }

    private static final Pattern PREFIX = Pattern.compile("^(?:§.|[^\\p{L}])*");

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

    static String clean(String name) {
        return PREFIX.matcher(name).replaceFirst("");
    }
}
