package io.github.maltenn.skyblockultimate.api.text;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * Remembers what each line of text means between two reads of the same things. Name tags and lore
 * are read several times a second and hardly ever change, so matching them again is wasted work.
 *
 * <p>Call {@link #begin} once at the start of a read and {@link #get} for each line. A line that a
 * whole read did not ask for is forgotten, so the memo never holds more than two reads' lines.
 * One thread only.
 *
 * @param <T> what a line means; {@code null} is a valid meaning and is remembered too
 */
@Experimental
public final class TextMemo<T> {
    private final Function<String, T> reader;
    private Map<String, T> current = new HashMap<>();
    private Map<String, T> previous = new HashMap<>();
    private List<Object> basis = List.of();

    /** @param reader reads one line; its answer may depend only on the line and on the basis */
    public TextMemo(Function<String, T> reader) {
        this.reader = Objects.requireNonNull(reader, "reader");
    }

    /**
     * Starts a read.
     *
     * @param basis what the meaning of a line depends on besides the line, such as the patterns in
     *     force; when it differs from the last read's, everything is read afresh
     */
    public void begin(Object... basis) {
        List<Object> next = List.of(basis);
        if (!next.equals(this.basis)) {
            this.basis = next;
            clear();
            return;
        }
        Map<String, T> oldest = previous;
        previous = current;
        oldest.clear();
        current = oldest;
    }

    /** What this line means. */
    public T get(String line) {
        T known = current.get(line);
        if (known != null || current.containsKey(line)) {
            return known;
        }
        T meaning = previous.containsKey(line) ? previous.get(line) : reader.apply(line);
        current.put(line, meaning);
        return meaning;
    }

    /** Forgets every line. */
    public void clear() {
        current.clear();
        previous.clear();
    }
}
