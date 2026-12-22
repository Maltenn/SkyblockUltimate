package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.command.PromptKeys.Question;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.features.everyday.PromptLine.Kind;
import io.github.maltenn.skyblockultimate.features.everyday.PromptLine.Prompt;
import java.util.List;
import java.util.Optional;

/** Which choices of a prompt the Yes and No keys stand for, and whether Yes needs a second press. */
record PromptAnswer(int yes, int no, boolean careful) {
    /** An Abiphone stops ringing long before the card would close (SkyHanni AbiphoneFeatures.kt: 20 s). */
    private static final long CALL_MILLIS = 20_000;

    /** @param hover the tooltips of the line, which can name a price */
    static PromptAnswer of(Prompt prompt, List<String> hover, List<String> recent) {
        int yes = only(prompt.choices(), PromptPatterns.YES, PromptPatterns.YES_GUESS);
        int no = only(prompt.choices(), PromptPatterns.NO, PromptPatterns.NO_GUESS);
        if (prompt.kind() == Kind.CALL) return new PromptAnswer(yes, -1, false);
        boolean unknown = prompt.subject().equals(prompt.kind().label);
        boolean costly = costly(prompt.line()) || costly(prompt.subject()) || hover.stream().anyMatch(PromptAnswer::costly)
                || recent.stream().anyMatch(line -> PromptPatterns.SPEAKER.compiled().matcher(line.strip()).matches()
                        && costly(line));
        return new PromptAnswer(yes, no, unknown || costly);
    }

    /** The one choice that matches, or -1 for none and for more than one. */
    private static int only(List<String> choices, TextPattern... patterns) {
        int found = -1;
        for (int i = 0; i < choices.size(); i++) {
            for (var pattern : patterns) {
                if (!pattern.compiled().matcher(choices.get(i)).matches()) continue;
                if (found >= 0) return -1;
                found = i;
                break;
            }
        }
        return found;
    }

    private static boolean costly(String text) {
        return PromptPatterns.COSTLY.compiled().matcher(text).find();
    }

    Optional<Question> question(Prompt prompt, long lifetimeMillis) {
        if (yes < 0 && no < 0) return Optional.empty();
        return Optional.of(new Question(prompt.line(), label(prompt, yes), label(prompt, no), careful,
                prompt.kind() == Kind.CALL ? Math.min(CALL_MILLIS, lifetimeMillis) : lifetimeMillis));
    }

    private static String label(Prompt prompt, int index) {
        return index < 0 ? "" : prompt.choices().get(index);
    }
}
