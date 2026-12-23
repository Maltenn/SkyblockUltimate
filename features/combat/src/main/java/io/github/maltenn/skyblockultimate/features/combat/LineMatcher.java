package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.regex.Matcher;

/**
 * One expression matched against line after line with a single matcher. A line without the pattern's anchor never
 * starts the expression, unless a correction from the data repository may have dropped the anchor. Take the groups
 * before asking for the next line. Client thread only.
 */
final class LineMatcher {
    private final TextPattern pattern;
    private Matcher matcher;

    LineMatcher(TextPattern pattern) {
        this.pattern = pattern;
    }

    /** The match of one whole line, or null, with a matcher of its own. */
    static Matcher once(TextPattern pattern, String line) {
        if (lacksAnchor(pattern, line)) return null;
        var matcher = pattern.compiled().matcher(line);
        return matcher.matches() ? matcher : null;
    }

    private static boolean lacksAnchor(TextPattern pattern, String line) {
        return pattern.anchor().isPresent() && !line.contains(pattern.anchor().get())
                && pattern.compiled().pattern().equals(pattern.regex());
    }

    /** The match of the whole line, or null. */
    Matcher match(String line) {
        if (lacksAnchor(pattern, line)) return null;
        var expression = pattern.compiled();
        if (matcher == null || matcher.pattern() != expression) matcher = expression.matcher(line);
        else matcher.reset(line);
        return matcher.matches() ? matcher : null;
    }

    boolean matches(String line) {
        return match(line) != null;
    }

    /** Whether any line matches once the spaces around it are gone. */
    boolean any(List<String> lines) {
        for (String line : lines) {
            if (matches(line.strip())) return true;
        }
        return false;
    }
}
