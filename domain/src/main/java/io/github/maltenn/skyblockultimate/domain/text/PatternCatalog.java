package io.github.maltenn.skyblockultimate.domain.text;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Every built-in text pattern of the domain readers (sidebar, tab list, menus, chat), by key, with
 * how sure we are of it and the remote override currently in force.
 *
 * <p>Readers ask the catalogue for a key's effective pattern each time they parse, so an override
 * from the data repository takes effect on the next update without the reader knowing. An override
 * must still match the pattern's examples and keep its named groups ({@link
 * TextPattern#withOverride}); one that does not is rejected and the built-in stays in force.
 *
 * <p>Used on the client thread only.
 */
public final class PatternCatalog {
    /** A built-in pattern and what we know about it. */
    public record Entry(TextPattern declared, Confidence confidence, String source) {
        public Entry {
            Objects.requireNonNull(declared, "declared");
            Objects.requireNonNull(confidence, "confidence");
            Objects.requireNonNull(source, "source");
        }
    }

    private final Map<Id, Entry> entries = new LinkedHashMap<>();
    private final Map<Id, TextPattern> effective = new LinkedHashMap<>();
    private final Map<Id, String> overrides = new LinkedHashMap<>();

    /**
     * Adds a built-in pattern.
     *
     * @param source where the wording comes from, for docs and the debug report
     * @return the pattern, so readers can keep it in a constant
     * @throws IllegalArgumentException if the key is already used
     */
    public TextPattern add(TextPattern pattern, Confidence confidence, String source) {
        if (entries.containsKey(pattern.key())) {
            throw new IllegalArgumentException("pattern key used twice: " + pattern.key());
        }
        entries.put(pattern.key(), new Entry(pattern, confidence, source));
        effective.put(pattern.key(), apply(pattern, overrides.get(pattern.key())));
        return pattern;
    }

    /** The pattern in force for a declared one: its override if a valid one exists, else itself. */
    public TextPattern get(TextPattern declared) {
        TextPattern current = effective.get(declared.key());
        if (current == null) {
            throw new IllegalArgumentException("pattern not in the catalogue: " + declared.key());
        }
        return current;
    }

    /**
     * Replaces every override. Keys the catalogue does not hold are ignored here (they may belong
     * to the chat dispatcher or to a newer mod version).
     *
     * @return rejected overrides with the reason, for the debug report
     */
    public Map<Id, String> setOverrides(Map<Id, String> newOverrides) {
        overrides.clear();
        overrides.putAll(newOverrides);
        Map<Id, String> rejected = new LinkedHashMap<>();
        for (Entry entry : entries.values()) {
            TextPattern declared = entry.declared();
            String regex = overrides.get(declared.key());
            try {
                effective.put(declared.key(), regex == null ? declared : declared.withOverride(regex));
            } catch (IllegalArgumentException e) {
                effective.put(declared.key(), declared);
                rejected.put(declared.key(), e.getMessage());
            }
        }
        return rejected;
    }

    public boolean contains(Id key) {
        return entries.containsKey(key);
    }

    /** Every built-in pattern, in the order added. */
    public Collection<Entry> entries() {
        return Collections.unmodifiableCollection(entries.values());
    }

    private static TextPattern apply(TextPattern declared, String regex) {
        if (regex == null) {
            return declared;
        }
        try {
            return declared.withOverride(regex);
        } catch (IllegalArgumentException e) {
            return declared;
        }
    }
}
