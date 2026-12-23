package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.regex.Matcher;

/** Matches a whole line, without starting the expression on lines that lack its literal. */
final class LineMatch {
    private LineMatch() {}

    /** The match, or null. A corrected expression may have lost the literal, so it always runs. */
    static Matcher of(TextPattern pattern, String line) {
        var expression = pattern.compiled();
        if (pattern.anchor().isPresent() && !line.contains(pattern.anchor().get())
                && expression.pattern().equals(pattern.regex())) return null;
        var matcher = expression.matcher(line);
        return matcher.matches() ? matcher : null;
    }
}
