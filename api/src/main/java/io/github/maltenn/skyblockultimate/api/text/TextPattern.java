package io.github.maltenn.skyblockultimate.api.text;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/**
 * A piece of Hypixel text the mod recognises, for example a chat line.
 *
 * <p>Every pattern has a stable key, a default regular expression and at least one real example
 * that it must match. The key lets the data repository replace the expression when Hypixel changes
 * its wording, without a mod release; the examples make sure a replacement still does its job.
 * Patterns are written against plain text without colour codes.
 *
 * @param key stable id, for example {@code garden.visitor.arrived}
 * @param regex expression that must match the whole text
 * @param examples real lines this pattern must match; at least one
 * @param anchor optional literal that every matching text contains. Texts without it are skipped
 *     before the expression runs, which keeps thousands of patterns cheap.
 */
@Experimental
public record TextPattern(Id key, String regex, List<String> examples, Optional<String> anchor, Pattern compiled) {
    /** Longest expression accepted, as a guard against runaway patterns from remote data. */
    public static final int MAX_REGEX_LENGTH = 1000;

    public TextPattern {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(regex, "regex");
        Objects.requireNonNull(compiled, "compiled");
        examples = List.copyOf(examples);
        anchor = anchor == null ? Optional.empty() : anchor;
        if (examples.isEmpty()) {
            throw new IllegalArgumentException("pattern " + key + " needs at least one example");
        }
        if (anchor.isPresent() && anchor.get().isEmpty()) {
            throw new IllegalArgumentException("pattern " + key + " has an empty anchor");
        }
        for (String example : examples) {
            if (anchor.isPresent() && !example.contains(anchor.get())) {
                throw new IllegalArgumentException(
                        "pattern " + key + ": example lacks the anchor '" + anchor.get() + "': " + example);
            }
            if (!compiled.matcher(example).matches()) {
                throw new IllegalArgumentException("pattern " + key + " does not match its example: " + example);
            }
        }
    }

    public static TextPattern of(String key, String regex, String... examples) {
        return create(Id.of(key), regex, List.of(examples), Optional.empty());
    }

    public static TextPattern anchored(String key, String anchor, String regex, String... examples) {
        return create(Id.of(key), regex, List.of(examples), Optional.of(anchor));
    }

    private static TextPattern create(Id key, String regex, List<String> examples, Optional<String> anchor) {
        if (regex.length() > MAX_REGEX_LENGTH) {
            throw new IllegalArgumentException("pattern " + key + " is longer than " + MAX_REGEX_LENGTH);
        }
        try {
            return new TextPattern(key, regex, examples, anchor, Pattern.compile(regex));
        } catch (PatternSyntaxException e) {
            throw new IllegalArgumentException("pattern " + key + " is not a valid expression: " + e.getMessage(), e);
        }
    }

    /**
     * Returns this pattern with a replacement expression, as delivered by the data repository.
     * The replacement must still match every declared example and expose the same named groups,
     * so code that reads the groups keeps working. The anchor is dropped, because the new wording may no
     * longer contain it.
     *
     * @throws IllegalArgumentException if the replacement is not acceptable
     */
    public TextPattern withOverride(String newRegex) {
        return withOverride(PatternOverride.of(newRegex));
    }

    /**
     * Returns this pattern with a replacement expression and, when the wording changed, the new
     * examples it must match instead of the declared ones. The named groups must stay the same.
     *
     * @throws IllegalArgumentException if the replacement is not acceptable
     */
    public TextPattern withOverride(PatternOverride override) {
        List<String> mustMatch = override.examples().isEmpty() ? examples : override.examples();
        TextPattern replaced = create(key, override.regex(), mustMatch, Optional.empty());
        if (!replaced.compiled.namedGroups().keySet().equals(compiled.namedGroups().keySet())) {
            throw new IllegalArgumentException("override of " + key + " changes the named groups");
        }
        return replaced;
    }
}
