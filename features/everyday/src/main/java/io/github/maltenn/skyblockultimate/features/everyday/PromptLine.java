package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.AbiphonePatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Pattern;

final class PromptLine {
    enum Kind {
        OPTIONS("Options"), YES_NO("Yes / No"), CALL("Call"), REQUEUE("Requeue");

        final String label;
        Kind(String label) { this.label = label; }
        String id() { return name().toLowerCase(Locale.ROOT); }
    }

    record Prompt(Kind kind, String subject, List<String> choices, String line) {
        boolean call() { return kind == Kind.CALL; }
        boolean hoppity() { return call() && subject.equals("Hoppity"); }
        Prompt named(String name) { return new Prompt(kind, name, choices, line); }
    }


    private PromptLine() {}

    static Optional<Prompt> read(String line, List<String> hover, List<String> recent,
                                 Function<TextPattern, Pattern> compiled) {
        for (var pattern : PromptPatterns.ALL) {
            var matcher = compiled.apply(pattern).matcher(line);
            if (matcher.matches()) return read(new TextMatch(pattern, line, matcher), hover, recent);
        }
        return Optional.empty();
    }

    // Keep the dispatcher's effective groups, including any data repository correction.
    static Optional<Prompt> read(TextMatch match, List<String> hover, List<String> recent) {
        String line = match.text().strip();
        Kind kind = match.pattern() == PromptPatterns.CALL ? Kind.CALL
                : match.pattern() == PromptPatterns.YES_NO ? Kind.YES_NO
                : match.pattern() == PromptPatterns.REQUEUE ? Kind.REQUEUE : Kind.OPTIONS;
        if (!PromptPatterns.SPEAKER.compiled().matcher(line).matches() && PromptPatterns.PLAYER.compiled().matcher(line).find()) return Optional.empty();

        // Generic yes/no brackets can also belong to invitations handled by calm chat.
        if (kind == Kind.YES_NO && (invite(line) || hover.stream().anyMatch(PromptLine::invite))) {
            return Optional.empty();
        }
        String labels = group(match, "choices");
        var brackets = PromptPatterns.BRACKET.compiled().matcher(labels.isEmpty() ? line : labels);
        List<String> choices = new ArrayList<>();
        while (brackets.find() && choices.size() < 6) {
            String label = brackets.group(1).strip();
            if (!label.isEmpty()) choices.add(label);
        }
        if (choices.size() < (kind == Kind.YES_NO || kind == Kind.OPTIONS ? 2 : 1)) return Optional.empty();
        String subject = group(match, kind == Kind.CALL ? "caller" : "question");
        if (subject.isEmpty()) {
            subject = kind == Kind.CALL ? caller(recent).orElse(kind.label) : npc(recent).orElse(kind.label);
        }
        return Optional.of(new Prompt(kind, subject, List.copyOf(choices), match.text()));
    }

    private static Optional<String> caller(List<String> recent) {
        for (String line : recent.reversed()) {
            var name = caller(line);
            if (name.isPresent()) return name;
        }
        return Optional.empty();
    }

    static Optional<String> caller(String line) {
        if (!line.contains("✆")) return Optional.empty();
        var match = AbiphonePatterns.HOPPITY.compiled().matcher(line);
        if (!match.matches()) {
            match = AbiphonePatterns.OTHER.compiled().matcher(line);
            if (!match.matches()) return Optional.empty();
        }
        return Optional.of(match.group("caller"));
    }

    private static boolean invite(String text) {
        return PromptPatterns.INVITE.compiled().matcher(text).find();
    }

    private static String group(TextMatch match, String name) {
        if (!match.result().namedGroups().containsKey(name)) return "";
        String value = match.group(name);
        return value == null ? "" : value.strip();
    }

    private static Optional<String> npc(List<String> recent) {
        for (String raw : recent.reversed()) {
            String line = raw.strip();
            if (!PromptPatterns.SPEAKER.compiled().matcher(line).matches()) continue;
            String text = line.substring(6).strip();
            int colon = text.indexOf(':');
            if (colon > 0 && colon < text.length() - 1) {
                return Optional.of(text.length() <= 48 ? text : text.substring(0, 47) + "…");
            }
        }
        return Optional.empty();
    }
}
