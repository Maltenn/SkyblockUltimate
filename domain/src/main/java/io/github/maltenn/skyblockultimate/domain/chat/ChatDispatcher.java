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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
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
    private Predicate<Id> disabled = key -> false;
    /** The groups to match, or {@code null} after a change: an island change makes hundreds at once. */
    private Group[] snapshot;

    public ChatDispatcher(ClientThread clientThread, ErrorSink errors) {
        this.clientThread = Objects.requireNonNull(clientThread);
        this.errors = Objects.requireNonNull(errors);
    }

    @Override
    public Subscription on(Id owner, TextPattern pattern, Consumer<? super TextMatch> handler) {
        clientThread.check("ChatPatterns.on");
        Registration registration =
                new Registration(Objects.requireNonNull(owner), pattern, Objects.requireNonNull(handler));
        Group group = groups.get(pattern.key());
        if (group == null) {
            group = new Group(pattern, effective(pattern));
            groups.put(pattern.key(), group);
        } else if (!group.declared.regex().equals(pattern.regex())) {
            throw new IllegalArgumentException("pattern key " + pattern.key() + " is used for two expressions");
        }
        group.add(registration);
        snapshot = null;
        Group joined = group;
        return () -> remove(joined, registration);
    }

    private void remove(Group group, Registration registration) {
        clientThread.check("Subscription.close");
        if (!registration.active) {
            return;
        }
        registration.active = false;
        group.remove(registration);
        if (group.registrations.length == 0) {
            groups.remove(group.declared.key());
        }
        snapshot = null;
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
            TextMatch match = new TextMatch(group.declared, plainText, matcher.toMatchResult());
            for (Registration registration : group.registrations) {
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
        return override == null ? declared : declared.withOverride(override);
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
        Registration[] registrations = new Registration[0];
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

        void add(Registration registration) {
            List<Registration> list = new ArrayList<>(List.of(registrations));
            list.add(registration);
            registrations = list.toArray(Registration[]::new);
        }

        void remove(Registration registration) {
            List<Registration> list = new ArrayList<>(List.of(registrations));
            list.remove(registration);
            registrations = list.toArray(Registration[]::new);
        }
    }

    private static final class Registration {
        final Id owner;
        final TextPattern pattern;
        final Consumer<? super TextMatch> handler;
        boolean active = true;

        Registration(Id owner, TextPattern pattern, Consumer<? super TextMatch> handler) {
            this.owner = owner;
            this.pattern = pattern;
            this.handler = handler;
        }
    }
}
