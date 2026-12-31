package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One matcher per expression for all lines of one read of a menu. Make a new one per read, so that it follows
 * remote corrections.
 */
final class PageMatchers {
    private final Function<TextPattern, Pattern> compiled;
    private final Map<TextPattern, Matcher> matchers = new IdentityHashMap<>(5); // a handful of patterns, not 32

    PageMatchers(Function<TextPattern, Pattern> compiled) {
        this.compiled = compiled;
    }

    /** The match of the whole line, valid until the same pattern is asked again, or null. */
    Matcher of(TextPattern pattern, String line) {
        var matcher = matchers.get(pattern);
        if (matcher == null) {
            matcher = compiled.apply(pattern).matcher(line);
            matchers.put(pattern, matcher);
        } else {
            matcher.reset(line);
        }
        return matcher.matches() ? matcher : null;
    }

    boolean matches(TextPattern pattern, String line) {
        return of(pattern, line) != null;
    }
}
