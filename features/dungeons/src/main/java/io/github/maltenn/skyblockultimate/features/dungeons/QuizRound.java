package io.github.maltenn.skyblockultimate.features.dungeons;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

final class QuizRound {
    enum Verdict { RIGHT, WRONG, UNKNOWN }

    record Option(char letter, String text, Verdict verdict) {
        String label() {
            return letter + " " + text;
        }
    }

    private final Map<Character, Option> options = new LinkedHashMap<>();
    private QuizData.Entry entry;

    void question(String slug) {
        if (options.isEmpty()) {
            entry = QuizData.ENTRIES.stream().filter(e -> e.slug().equals(slug)).findFirst().orElse(null);
        }
    }

    QuizData.Entry entry() {
        return entry;
    }

    String slug() {
        return entry == null ? "unknown" : entry.slug();
    }

    Verdict verdict(boolean matched, String text, Instant now) {
        if (entry == null || text == null || text.isBlank()) return Verdict.UNKNOWN;
        boolean right = switch (entry.kind()) {
            case EXCLUDE -> !matched;
            case FIXED -> matched;
            case YEAR -> QuizYear.matches(now, text);
        };
        return right ? Verdict.RIGHT : Verdict.WRONG;
    }

    void option(char letter, String text, Verdict verdict) {
        if ("ⓐⓑⓒ".indexOf(letter) >= 0 && text != null && !text.isBlank()) {
            options.putIfAbsent(letter, new Option(letter, text, verdict));
        }
    }

    int size() {
        return options.size();
    }

    List<Option> candidates() {
        return options.values().stream().filter(o -> o.verdict() == Verdict.RIGHT).toList();
    }

    Optional<Option> answer() {
        var right = candidates();
        return entry != null && right.size() == 1 ? Optional.of(right.getFirst()) : Optional.empty();
    }

    String state() {
        if (options.isEmpty()) return "waiting";
        if (entry == null) return "unknown";
        return answer().isPresent() ? "answer" : "unsure";
    }
}
