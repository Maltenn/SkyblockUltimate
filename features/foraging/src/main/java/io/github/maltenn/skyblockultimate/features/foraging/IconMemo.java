package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * What the icon in each slot means. Hypixel sends the whole menu again when one icon changes, so an icon that stayed
 * equal keeps its meaning until one of the patterns it was read with is corrected. Client thread only.
 */
final class IconMemo<T> {
    private record Known<T>(MenuItem item, T meaning) {}

    private final Function<TextPattern, Pattern> compiled;
    private final List<TextPattern> patterns;
    private final BiFunction<MenuItem, PageMatchers, T> reader;
    private final Pattern[] basis;
    private final Map<Integer, Known<T>> known = new HashMap<>();
    private PageMatchers matchers;

    /**
     * @param patterns every pattern the reader asks for
     * @param reader reads one icon; its answer may depend only on the icon and the patterns
     */
    IconMemo(Function<TextPattern, Pattern> compiled, List<TextPattern> patterns,
             BiFunction<MenuItem, PageMatchers, T> reader) {
        this.compiled = compiled;
        this.patterns = patterns;
        this.reader = reader;
        basis = new Pattern[patterns.size()];
    }

    /** Call once before the icons of a menu are read. */
    void begin() {
        matchers = null;
        for (int i = 0; i < basis.length; i++) {
            Pattern now = compiled.apply(patterns.get(i));
            if (basis[i] != now) {
                basis[i] = now;
                known.clear();
            }
        }
    }

    T get(MenuItem item) {
        var last = known.get(item.slot());
        if (last != null && last.item.equals(item)) return last.meaning;
        if (matchers == null) matchers = new PageMatchers(compiled);
        T meaning = reader.apply(item, matchers);
        known.put(item.slot(), new Known<>(item, meaning));
        return meaning;
    }
}
