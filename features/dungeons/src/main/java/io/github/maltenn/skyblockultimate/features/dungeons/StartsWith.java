package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

final class StartsWith {
    record Board(char letter, List<Integer> targets, List<Integer> done, List<Integer> others) {
    }

    private StartsWith() {
    }

    static Optional<Board> read(Menu menu) {
        return read(menu, Set.of());
    }

    /** {@code clicked} are slots known to be done although their glint cannot show it. */
    static Optional<Board> read(Menu menu, Set<Integer> clicked) {
        String letter = menu.titleDetail().orElse("").toUpperCase(Locale.ROOT);
        if (TerminalMenu.kind(menu).orElse(null) != TerminalMenu.Kind.STARTS_WITH || letter.length() != 1) {
            return Optional.empty();
        }
        var targets = new ArrayList<Integer>();
        var done = new ArrayList<Integer>();
        var others = new ArrayList<Integer>();
        var prefix = TerminalMenu.PREFIX.compiled().matcher("");
        for (var item : TerminalMenu.inner(menu)) {
            if (item.itemId().endsWith("glass_pane")) {
                continue;
            }
            if (TerminalMenu.clicked(item) || clicked.contains(item.slot())) {
                done.add(item.slot());
            } else if (TerminalMenu.clean(item.name(), prefix).toUpperCase(Locale.ROOT).startsWith(letter)) {
                targets.add(item.slot());
            } else {
                others.add(item.slot());
            }
        }
        if (targets.isEmpty() && done.isEmpty() && others.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Board(letter.charAt(0), List.copyOf(targets), List.copyOf(done), List.copyOf(others)));
    }
}
