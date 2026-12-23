package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.regex.Matcher;

/**
 * One expression matched against line after line with a single matcher. A line without the pattern's
 * anchor never starts the expression, unless a correction from the data repository may have dropped
 * the anchor. Take the groups before asking for the next line. One thread only.
 */
final class LineMatcher {
    private final TextPattern pattern;
    private final String anchor;
    private Matcher matcher;

    LineMatcher(TextPattern pattern) {
        this.pattern = pattern;
        anchor = pattern.anchor().orElse(null);
    }

    /** The match of the whole line, or null. */
    Matcher match(String line) {
        var expression = pattern.compiled();
        if (anchor != null && !line.contains(anchor) && expression.pattern().equals(pattern.regex())) return null;
        if (matcher == null || matcher.pattern() != expression) matcher = expression.matcher(line);
        else matcher.reset(line);
        return matcher.matches() ? matcher : null;
    }

    boolean matches(String line) {
        return match(line) != null;
    }
}
