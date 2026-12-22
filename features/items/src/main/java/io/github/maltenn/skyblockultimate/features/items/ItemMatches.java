package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Skip regex allocation on unrelated stacks. A remote expression can change the literal too. */
final class ItemMatches {
    private ItemMatches() {}

    static boolean matches(TextPattern pattern, String line, String literal) {
        var compiled = pattern.compiled();
        return (!compiled.pattern().equals(pattern.regex()) || line.contains(literal))
                && compiled.matcher(line).matches();
    }
}
