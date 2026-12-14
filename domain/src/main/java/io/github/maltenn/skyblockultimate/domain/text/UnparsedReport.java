package io.github.maltenn.skyblockultimate.domain.text;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.SequencedSet;

/**
 * Text the readers saw but did not recognise: a new sidebar line, an unknown tab widget, a menu
 * title without a type (docs/architecture.md section 5.2). Shown in the debug report so that new
 * game text is noticed and added to the catalogue. Bounded: the oldest entries are dropped first.
 */
public final class UnparsedReport {
    /** Most entries kept. */
    public static final int CAPACITY = 300;

    /** One unrecognised text. {@code source} is for example {@code sidebar} or {@code tab.widget}. */
    public record Entry(String source, String text) {
        public Entry {
            Objects.requireNonNull(source, "source");
            Objects.requireNonNull(text, "text");
        }
    }

    private final SequencedSet<Entry> entries = new LinkedHashSet<>();

    public void add(String source, String text) {
        Entry entry = new Entry(source, text);
        if (entries.contains(entry)) {
            return;
        }
        if (entries.size() >= CAPACITY) {
            entries.removeFirst();
        }
        entries.add(entry);
    }

    public List<Entry> entries() {
        return new ArrayList<>(entries);
    }

    public void clear() {
        entries.clear();
    }
}
