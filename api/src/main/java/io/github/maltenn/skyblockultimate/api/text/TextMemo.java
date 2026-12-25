package io.github.maltenn.skyblockultimate.api.text;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Arrays;
import java.util.HashMap;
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
    private static final class Known<T> {
        final T meaning;
        /** The read that asked for it last. */
        int read;

        Known(T meaning) {
            this.meaning = meaning;
        }
    }

    private final Function<String, T> reader;
    private final Map<String, Known<T>> lines = new HashMap<>();
    private Object[] basis = {};
    private int read;
    /** How many of the lines this read asked for. */
    private int asked;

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
        for (Object part : basis) {
            Objects.requireNonNull(part, "basis");
        }
        if (!Arrays.equals(basis, this.basis)) {
            this.basis = basis.clone();
            clear();
            return;
        }
        if (asked < lines.size()) {
            lines.values().removeIf(known -> known.read != read);
        }
        read++;
        asked = 0;
    }

    /** What this line means. */
    public T get(String line) {
        Known<T> known = lines.get(line);
        if (known == null) {
            known = new Known<>(reader.apply(line));
            known.read = read - 1;
            lines.put(line, known);
        }
        if (known.read != read) {
            known.read = read;
            asked++;
        }
        return known.meaning;
    }

    /** Forgets every line. */
    public void clear() {
        lines.clear();
        asked = 0;
    }
}
