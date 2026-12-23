package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Matches many whole lines against one pattern during one read: one matcher for all of them, and none for lines
 * without the pattern's literal. Make a new one per read, so that it follows remote corrections.
 */
final class LineMatcher {
    private final Pattern expression;
    /** Null when there is none, or when a corrected expression may have lost it. */
    private final String literal;
    private Matcher matcher;

    LineMatcher(TextPattern pattern) {
        expression = pattern.compiled();
        literal = expression.pattern().equals(pattern.regex()) ? pattern.anchor().orElse(null) : null;
    }

    /** The match, valid until the next call, or null. */
    Matcher of(String line) {
        if (literal != null && !line.contains(literal)) return null;
        if (matcher == null) matcher = expression.matcher(line);
        else matcher.reset(line);
        return matcher.matches() ? matcher : null;
    }

    boolean matches(String line) {
        return of(line) != null;
    }
}
