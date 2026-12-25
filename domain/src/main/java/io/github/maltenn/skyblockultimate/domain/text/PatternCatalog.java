package io.github.maltenn.skyblockultimate.domain.text;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.text.PatternOverride;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Every built-in text pattern of the domain readers (sidebar, tab list, menus, chat), by key, with
 * how sure we are of it and the remote override currently in force.
 *
 * <p>Readers ask the catalogue for a key's effective expression each time they parse
 * ({@link #compiled}), so an override from the data repository takes effect on the next update
 * without the reader knowing. An override must match its own examples of the new wording (or the
 * declared examples when it brings none) and keep the named groups ({@link
 * TextPattern#withOverride(PatternOverride)}); one that does not is rejected and the built-in stays
 * in force. A pattern switched off by the kill switch matches nothing.
 *
 * <p>Used on the client thread only.
 */
public final class PatternCatalog {
    /** Register related defaults with the same evidence, preserving stronger replay evidence. */
    public void observed(String source, TextPattern... patterns) {
        for (TextPattern pattern : patterns) {
            String key = pattern.key().value();
            add(pattern, LiveEvidence.confidence(key, Confidence.OBSERVED), LiveEvidence.source(key, source));
        }
    }

    public void unverified(TextPattern... patterns) {
        for (TextPattern pattern : patterns) {
            add(pattern, Confidence.UNVERIFIED, "no reference");
        }
    }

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
    private final Map<Id, PatternOverride> overrides = new LinkedHashMap<>();
    /** The last matcher of each pattern asked for through {@link #match}. */
    private final Map<Id, Matcher> matchers = new HashMap<>();
    private Predicate<Id> disabled = key -> false;

    /** Matches no text: what a reader sees for a pattern the kill switch turned off. */
    private static final Pattern NOTHING = Pattern.compile("(?!)");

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

    /**
     * The expression in force for a declared pattern: its override if a valid one exists, else its
     * own; one that matches nothing if the pattern is switched off.
     */
    public Pattern compiled(TextPattern declared) {
        TextPattern current = get(declared);
        return disabled.test(declared.key()) ? NOTHING : current.compiled();
    }

    /**
     * Matches a whole text with the expression in force, without a new matcher per text: the readers try most
     * expressions on every line of the sidebar, tab list and action bar.
     *
     * @return the match, or null if there is none. It is only valid until the next call for the same pattern.
     */
    public Matcher match(TextPattern declared, String text) {
        Pattern inForce = compiled(declared);
        Matcher matcher = matchers.get(declared.key());
        if (matcher == null || matcher.pattern() != inForce) { // new, or corrected or switched off meanwhile
            matcher = inForce.matcher(text);
            matchers.put(declared.key(), matcher);
        } else {
            matcher.reset(text);
        }
        return matcher.matches() ? matcher : null;
    }

    /** Whether the kill switch turned this pattern off. */
    public boolean isDisabled(Id key) {
        return disabled.test(key);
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
     * Replaces every override and the kill-switch test. Keys the catalogue does not hold are
     * ignored here (they may belong to the chat dispatcher or to a newer mod version).
     *
     * @param isDisabled true for pattern keys the kill switch turns off
     * @return rejected overrides with the reason, for the debug report
     */
    public Map<Id, String> setRemote(Map<Id, PatternOverride> newOverrides, Predicate<Id> isDisabled) {
        overrides.clear();
        overrides.putAll(newOverrides);
        disabled = Objects.requireNonNull(isDisabled);
        Map<Id, String> rejected = new LinkedHashMap<>();
        for (Entry entry : entries.values()) {
            TextPattern declared = entry.declared();
            PatternOverride override = overrides.get(declared.key());
            try {
                effective.put(declared.key(), override == null ? declared : declared.withOverride(override));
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

    private static TextPattern apply(TextPattern declared, PatternOverride override) {
        if (override == null) {
            return declared;
        }
        try {
            return declared.withOverride(override);
        } catch (IllegalArgumentException e) {
            return declared;
        }
    }
}
