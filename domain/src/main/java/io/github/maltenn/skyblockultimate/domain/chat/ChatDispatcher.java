package io.github.maltenn.skyblockultimate.domain.chat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.PatternOverride;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.CostMeter;
import io.github.maltenn.skyblockultimate.core.ErrorSink;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Matches each chat line once against the patterns of the currently active features.
 *
 * <p>Registrations of the same pattern key share one match attempt, and a pattern with an anchor
 * is skipped with a plain substring test when the anchor is absent. Remote overrides replace the
 * expression of a key without the registering feature noticing.
 */
public final class ChatDispatcher implements ChatPatterns {
    /** Lines longer than this are not matched at all. Real chat lines are far shorter. */
    public static final int MAX_TEXT_LENGTH = 2048;

    private final ClientThread clientThread;
    private final ErrorSink errors;
    private final Map<Id, Group> groups = new HashMap<>();
    private final Map<Id, PatternOverride> overrides = new HashMap<>();
    /** Patterns with their valid override: checking one compiles it, and features ask again on every island. */
    private final Map<Id, Corrected> corrected = new HashMap<>();

    private record Corrected(TextPattern declared, TextPattern pattern) {
    }

    private Predicate<Id> disabled = key -> false;
    /** The groups to match, or {@code null} after a change: an island change makes hundreds at once. */
    private Group[] snapshot;
    private static final Registration[] NONE = {};
    /** By the list itself, not by what it holds: comparing would cost as much as registering. */
    private final Map<List<TextPattern>, PatternSet> sets = new IdentityHashMap<>();
    private long nextSequence;

    public ChatDispatcher(ClientThread clientThread, ErrorSink errors) {
        this.clientThread = Objects.requireNonNull(clientThread);
        this.errors = Objects.requireNonNull(errors);
    }

    @Override
    public Subscription on(Id owner, TextPattern pattern, Consumer<? super TextMatch> handler) {
        clientThread.check("ChatPatterns.on");
        Registration registration = register(owner, handler);
        Group group = group(pattern);
        group.registrations = with(group.registrations, registration);
        return () -> {
            clientThread.check("Subscription.close");
            if (registration.active) {
                registration.active = false;
                group.registrations = without(group.registrations, registration);
                dropIfUnused(group);
            }
        };
    }

    @Override
    public Subscription onAny(Id owner, List<TextPattern> patterns, Consumer<? super TextMatch> handler) {
        clientThread.check("ChatPatterns.onAny");
        Registration registration = register(owner, handler);
        PatternSet set = sets.get(patterns);
        if (set == null) {
            List<Group> made = new ArrayList<>(patterns.size());
            try {
                for (TextPattern pattern : patterns) {
                    made.add(group(pattern));
                }
            } catch (RuntimeException e) {
                made.forEach(this::dropIfUnused); // one key for two expressions: nothing of this list stays
                throw e;
            }
            set = new PatternSet(made.toArray(Group[]::new));
            if (Arrays.stream(set.groups).anyMatch(group -> group.set != null)) {
                return ChatPatterns.super.onAny(owner, patterns, handler); // shares patterns with another list
            }
            for (Group group : set.groups) {
                group.set = set;
            }
            sets.put(patterns, set);
        }
        set.registrations = with(set.registrations, registration);
        PatternSet joined = set;
        return () -> {
            clientThread.check("Subscription.close");
            if (registration.active) {
                registration.active = false;
                joined.registrations = without(joined.registrations, registration);
                if (joined.registrations.length == 0) {
                    sets.remove(patterns);
                    for (Group group : joined.groups) {
                        group.set = null;
                        dropIfUnused(group);
                    }
                }
            }
        };
    }

    private Registration register(Id owner, Consumer<? super TextMatch> handler) {
        return new Registration(Objects.requireNonNull(owner), Objects.requireNonNull(handler), nextSequence++);
    }

    private Group group(TextPattern pattern) {
        Group group = groups.get(pattern.key());
        if (group == null) {
            group = new Group(pattern, effective(pattern));
            groups.put(pattern.key(), group);
            snapshot = null;
        } else if (!group.declared.regex().equals(pattern.regex())) {
            throw new IllegalArgumentException("pattern key " + pattern.key() + " is used for two expressions");
        }
        return group;
    }

    private void dropIfUnused(Group group) {
        if (group.registrations.length == 0 && group.set == null) {
            groups.remove(group.declared.key());
            snapshot = null;
        }
    }

    /**
     * Replaces the remote overrides (pattern key to expression). An override that fails validation
     * is ignored and the built-in expression stays in use.
     *
     * @return the keys whose override was rejected, with the reason, for the debug report
     */
    public Map<Id, String> setOverrides(Map<Id, String> newOverrides) {
        Map<Id, PatternOverride> converted = new HashMap<>();
        newOverrides.forEach((key, regex) -> converted.put(key, PatternOverride.of(regex)));
        return setRemote(converted, key -> false);
    }

    /**
     * Applies what the data repository says about patterns: replacement expressions (with the new
     * wording's examples) and patterns switched off by the kill switch. A disabled pattern is not
     * matched at all, so its features simply receive nothing. An override that fails validation
     * is ignored and the built-in expression stays in use.
     *
     * @return the keys whose override was rejected, with the reason, for the debug report
     */
    public Map<Id, String> setRemote(Map<Id, PatternOverride> newOverrides, Predicate<Id> isDisabled) {
        clientThread.check("ChatDispatcher.setRemote");
        overrides.clear();
        corrected.clear();
        overrides.putAll(newOverrides);
        disabled = Objects.requireNonNull(isDisabled);
        Map<Id, String> rejected = new HashMap<>();
        for (Group group : groups.values()) {
            try {
                group.effective = effectiveOrThrow(group.declared);
            } catch (IllegalArgumentException e) {
                group.effective = group.declared;
                rejected.put(group.declared.key(), e.getMessage());
            }
        }
        snapshot = null;
        return rejected;
    }

    /** Called by the capture layer for every chat line, with colour codes already removed. */
    public void dispatch(String plainText) {
        dispatch(plainText, plainText);
    }

    /** @param formatted the same line with its colour codes, for {@link TextMatch#colour} */
    public void dispatch(String plainText, String formatted) {
        clientThread.check("ChatDispatcher.dispatch");
        if (plainText.length() > MAX_TEXT_LENGTH) {
            return;
        }
        for (Group group : snapshot()) {
            TextPattern pattern = group.effective;
            if (pattern.anchor().isPresent() && !plainText.contains(pattern.anchor().get())) {
                continue;
            }
            Id matching = CostMeter.enter(group.declared.key());
            Matcher matcher = group.matcher(plainText);
            boolean matches = matcher.matches();
            CostMeter.leave(matching);
            if (!matches) {
                continue;
            }
            TextMatch match = new TextMatch(group.declared, plainText, matcher.toMatchResult(), formatted);
            for (Registration registration : group.listeners()) {
                if (registration.active) {
                    Id before = CostMeter.enter(registration.owner);
                    try {
                        registration.handler.accept(match);
                    } catch (RuntimeException | LinkageError | AssertionError e) {
                        errors.report(registration.owner, "chat pattern " + group.declared.key(), e);
                    } finally {
                        CostMeter.leave(before);
                    }
                }
            }
        }
    }

    /** Number of distinct patterns currently being matched, for diagnostics. */
    public int activePatterns() {
        return snapshot().length;
    }

    /** What the features that are active now listen for, in the order of their keys. For the benchmark. */
    public List<TextPattern> listening() {
        return groups.values().stream().map(group -> group.declared)
                .sorted(Comparator.comparing(pattern -> pattern.key().value())).toList();
    }

    private TextPattern effective(TextPattern declared) {
        try {
            return effectiveOrThrow(declared);
        } catch (IllegalArgumentException e) {
            return declared;
        }
    }

    private TextPattern effectiveOrThrow(TextPattern declared) {
        PatternOverride override = overrides.get(declared.key());
        if (override == null) {
            return declared;
        }
        Corrected known = corrected.get(declared.key());
        if (known == null || known.declared != declared) {
            known = new Corrected(declared, declared.withOverride(override));
            corrected.put(declared.key(), known);
        }
        return known.pattern;
    }

    private Group[] snapshot() {
        if (snapshot == null) {
            Predicate<Id> off = disabled;
            snapshot = groups.values().stream().filter(g -> !off.test(g.declared.key())).toArray(Group[]::new);
        }
        return snapshot;
    }

    private static final class Group {
        final TextPattern declared;
        TextPattern effective;
        /** Who asked for this pattern alone. */
        Registration[] registrations = NONE;
        /** Who asked for a list with this pattern in it, or {@code null}. */
        PatternSet set;
        private Matcher matcher;

        Group(TextPattern declared, TextPattern effective) {
            this.declared = declared;
            this.effective = effective;
        }

        /** One matcher per pattern, not one per line. Handlers only ever see a copy of its result. */
        Matcher matcher(String text) {
            Pattern compiled = effective.compiled();
            if (matcher == null || matcher.pattern() != compiled) {
                matcher = compiled.matcher(text);
            }
            return matcher.reset(text);
        }

        /** Both kinds in the order they came. */
        Registration[] listeners() {
            if (set == null) {
                return registrations;
            }
            if (registrations.length == 0) {
                return set.registrations;
            }
            Registration[] all = Arrays.copyOf(registrations, registrations.length + set.registrations.length);
            System.arraycopy(set.registrations, 0, all, registrations.length, set.registrations.length);
            Arrays.sort(all, Comparator.comparingLong(registration -> registration.sequence));
            return all;
        }
    }

    /** A list of patterns that features share, see {@link #onAny}. */
    private static final class PatternSet {
        final Group[] groups;
        Registration[] registrations = NONE;

        PatternSet(Group[] groups) {
            this.groups = groups;
        }
    }

    // The arrays are replaced, never mutated, so a handler may add and close registrations.

    private static Registration[] with(Registration[] all, Registration added) {
        Registration[] next = Arrays.copyOf(all, all.length + 1);
        next[all.length] = added;
        return next;
    }

    /** {@code gone} is in {@code all}: each is taken out once. */
    private static Registration[] without(Registration[] all, Registration gone) {
        if (all.length == 1) {
            return NONE;
        }
        Registration[] next = new Registration[all.length - 1];
        int to = 0;
        for (Registration registration : all) {
            if (registration != gone) {
                next[to++] = registration;
            }
        }
        return next;
    }

    private static final class Registration {
        final Id owner;
        final Consumer<? super TextMatch> handler;
        final long sequence;
        boolean active = true;

        Registration(Id owner, Consumer<? super TextMatch> handler, long sequence) {
            this.owner = owner;
            this.handler = handler;
            this.sequence = sequence;
        }
    }
}
