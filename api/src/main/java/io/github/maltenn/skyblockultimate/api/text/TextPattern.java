package io.github.maltenn.skyblockultimate.api.text;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.annotation.Internal;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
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
 * <p>{@link #compiled()} returns the expression in force: a remote correction or the kill switch
 * applied through {@link #applyRemote} reaches every caller, also code that matches with the
 * constant directly instead of through the pattern catalogue.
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
        return declare(create(Id.of(key), regex, List.of(examples), Optional.empty()));
    }

    public static TextPattern anchored(String key, String anchor, String regex, String... examples) {
        return declare(create(Id.of(key), regex, List.of(examples), Optional.of(anchor)));
    }

    /**
     * The expression in force for this pattern: a validated remote override of its key, one that
     * matches nothing when the kill switch turned the key off, else its own. An override only
     * applies to patterns with the declared wording (or the override's), so an unrelated pattern
     * that happens to reuse the key keeps its own expression.
     */
    @Override
    public Pattern compiled() {
        Map<Id, Live> current = live;
        if (current.isEmpty()) {
            return compiled;
        }
        Live entry = current.get(key);
        if (entry == null || !(regex.equals(entry.declaredRegex) || regex.equals(entry.pattern.pattern()))) {
            return compiled;
        }
        return entry.pattern;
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
        return replace(override);
    }

    private TextPattern replace(PatternOverride override) {
        List<String> mustMatch = override.examples().isEmpty() ? examples : override.examples();
        TextPattern replaced = create(key, override.regex(), mustMatch, Optional.empty());
        if (!replaced.compiled.namedGroups().keySet().equals(compiled.namedGroups().keySet())) {
            throw new IllegalArgumentException("override of " + key + " changes the named groups");
        }
        return replaced;
    }

    // Remote corrections for every declared pattern. Written on the client thread when the data
    // repository delivers, read from any thread; patterns of classes loaded later pick theirs up
    // when they are declared.
    private record Live(String declaredRegex, Pattern pattern) {}

    private static final Pattern NOTHING = Pattern.compile("(?!)");
    private static final Map<Id, TextPattern> DECLARED = new HashMap<>();
    private static Map<Id, PatternOverride> remoteOverrides = Map.of();
    private static Predicate<Id> remoteDisabled = id -> false;
    private static volatile Map<Id, Live> live = Map.of();

    private static synchronized TextPattern declare(TextPattern pattern) {
        TextPattern first = DECLARED.putIfAbsent(pattern.key, pattern);
        if (first == null && (remoteDisabled.test(pattern.key) || remoteOverrides.containsKey(pattern.key))) {
            Map<Id, Live> next = new HashMap<>(live);
            resolve(pattern, next, new LinkedHashMap<>());
            live = Map.copyOf(next);
        }
        return pattern;
    }

    /**
     * Applies the data repository's pattern corrections and kill switch to every pattern made with
     * {@link #of} or {@link #anchored}, now and for those declared later. Each override is checked
     * like {@link #withOverride(PatternOverride)}; a rejected one leaves the built-in in force.
     * Replaces whatever was applied before; an empty map and a predicate that is always false undo it.
     *
     * @param isDisabled true for pattern keys the kill switch turns off
     * @return rejected overrides of already declared patterns, with the reason
     */
    @Internal
    public static synchronized Map<Id, String> applyRemote(Map<Id, PatternOverride> overrides, Predicate<Id> isDisabled) {
        remoteOverrides = Map.copyOf(overrides);
        remoteDisabled = Objects.requireNonNull(isDisabled, "isDisabled");
        Map<Id, Live> next = new HashMap<>();
        Map<Id, String> rejected = new LinkedHashMap<>();
        for (TextPattern declared : DECLARED.values()) {
            resolve(declared, next, rejected);
        }
        live = Map.copyOf(next);
        return rejected;
    }

    private static void resolve(TextPattern declared, Map<Id, Live> into, Map<Id, String> rejected) {
        if (remoteDisabled.test(declared.key)) {
            into.put(declared.key, new Live(declared.regex, NOTHING));
            return;
        }
        PatternOverride override = remoteOverrides.get(declared.key);
        if (override == null) {
            return;
        }
        try {
            into.put(declared.key, new Live(declared.regex, declared.replace(override).compiled));
        } catch (IllegalArgumentException e) {
            rejected.put(declared.key, e.getMessage());
        }
    }
}
