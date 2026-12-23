package io.github.maltenn.skyblockultimate.features.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * What the text on a name tag means, for many tags read several times a second. Unlike
 * {@link io.github.maltenn.skyblockultimate.api.text.TextMemo} it does no bookkeeping per read, so tags that stay
 * the same cost nothing. It forgets everything when a pattern was corrected and when it holds {@value #LIMIT} texts,
 * which the health on mobs' tags fills. Only for a meaning that follows from the text alone. Client thread only.
 */
final class TagMemo<T> {
    static final int LIMIT = 512;

    private final Function<String, T> reader;
    private final Map<String, T> known = new HashMap<>();
    private Pattern first;
    private Pattern second;
    private Pattern third;
    private Pattern fourth;

    /** @param reader reads one text; never answers null */
    TagMemo(Function<String, T> reader) {
        this.reader = reader;
    }

    /** Call before each read with the expressions in force. */
    void begin(Pattern first, Pattern second) {
        begin(first, second, null, null);
    }

    void begin(Pattern first, Pattern second, Pattern third, Pattern fourth) {
        if (this.first == first && this.second == second && this.third == third && this.fourth == fourth
                && known.size() < LIMIT) return;
        this.first = first;
        this.second = second;
        this.third = third;
        this.fourth = fourth;
        known.clear();
    }

    T get(String text) {
        T meaning = known.get(text);
        if (meaning == null) {
            meaning = reader.apply(text);
            known.put(text, meaning);
        }
        return meaning;
    }
}
