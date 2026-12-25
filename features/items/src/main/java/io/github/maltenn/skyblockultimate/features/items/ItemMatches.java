package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.Optional;

/** Skip regex allocation on unrelated stacks. A remote expression can change the literal too. */
final class ItemMatches {
    private ItemMatches() {}

    static boolean matches(TextPattern pattern, String line, String literal) {
        var compiled = pattern.compiled();
        return (!compiled.pattern().equals(pattern.regex()) || line.contains(literal))
                && compiled.matcher(line).matches();
    }

    /** The first item in a menu whose whole name fits. */
    static Optional<MenuItem> named(Menu menu, TextPattern pattern) {
        var name = pattern.compiled().matcher("");
        for (var item : menu.items()) {
            if (name.reset(item.name().strip()).matches()) return Optional.of(item);
        }
        return Optional.empty();
    }
}
