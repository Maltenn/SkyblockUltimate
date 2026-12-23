package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * What a menu title means. A menu reports the same title with every repaint, so the last answer is kept until the
 * title or an expression in force changes.
 */
final class TitleMatch<T> {
    private final Function<TextPattern, Pattern> compiled;
    private final List<TextPattern> patterns;
    private final Function<String, T> reader;
    private final Pattern[] basis;
    private String title;
    private T meaning;

    /** @param reader its answer may depend only on the title and the patterns; null is an answer too */
    TitleMatch(Function<TextPattern, Pattern> compiled, List<TextPattern> patterns, Function<String, T> reader) {
        this.compiled = compiled;
        this.patterns = patterns;
        this.reader = reader;
        basis = new Pattern[patterns.size()];
    }

    static TitleMatch<Boolean> of(TextPattern pattern) {
        return new TitleMatch<>(TextPattern::compiled, List.of(pattern),
                title -> pattern.compiled().matcher(title).matches());
    }

    T get(String next) {
        boolean known = next.equals(title);
        for (int i = 0; i < basis.length; i++) {
            Pattern now = compiled.apply(patterns.get(i));
            if (basis[i] != now) {
                basis[i] = now;
                known = false;
            }
        }
        if (!known) {
            title = null;
            meaning = reader.apply(next);
            title = next;
        }
        return meaning;
    }
}
