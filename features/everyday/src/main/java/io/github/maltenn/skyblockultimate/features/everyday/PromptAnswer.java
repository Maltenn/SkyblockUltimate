package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.command.PromptKeys.Question;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.features.everyday.PromptLine.Kind;
import io.github.maltenn.skyblockultimate.features.everyday.PromptLine.Prompt;
import java.util.List;

/**
 * Which choices of a prompt the Yes and No keys stand for, and whether an answer needs a second press.
 *
 * @param speaker who asks, or empty
 * @param text what they said last, or the question itself
 */
record PromptAnswer(int yes, int no, boolean careful, String speaker, String text) {
    /** An Abiphone stops ringing long before the question would close (SkyHanni AbiphoneFeatures.kt: 20 s). */
    private static final long CALL_MILLIS = 20_000;

    /** @param hover the tooltips of the line, which can name a price */
    static PromptAnswer of(Prompt prompt, List<String> hover, List<String> recent) {
        int yes = only(prompt.choices(), PromptPatterns.YES, PromptPatterns.YES_GUESS);
        int no = only(prompt.choices(), PromptPatterns.NO, PromptPatterns.NO_GUESS);
        if (prompt.kind() == Kind.CALL) return new PromptAnswer(yes, -1, false,
                prompt.subject().equals(prompt.kind().label) ? "Abiphone" : prompt.subject(), "Calls you.");
        boolean unknown = prompt.subject().equals(prompt.kind().label);
        boolean costly = costly(prompt.line()) || costly(prompt.subject()) || hover.stream().anyMatch(PromptAnswer::costly)
                || recent.stream().anyMatch(line -> PromptPatterns.SPEAKER.compiled().matcher(line.strip()).matches()
                        && costly(line));
        String speaker = "", text = "";
        for (String line : recent.reversed()) {
            String said = line.strip();
            if (!PromptPatterns.SPEAKER.compiled().matcher(said).matches() || said.indexOf(':') < 0) continue;
            speaker = said.substring(6, said.indexOf(':')).strip();
            text = said.substring(said.indexOf(':') + 1).strip();
            break;
        }
        // A question in the line of the choices itself.
        String line = prompt.line().strip();
        if (PromptPatterns.SPEAKER.compiled().matcher(line).matches() && line.indexOf(':') > 0) {
            speaker = line.substring(6, line.indexOf(':')).strip();
            line = line.substring(line.indexOf(':') + 1).strip();
        }
        int choices = line.indexOf('['), question = line.lastIndexOf('?', choices < 0 ? line.length() : choices);
        if (question > 0) text = line.substring(0, question + 1);
        return new PromptAnswer(yes, no, unknown || costly, speaker, text);
    }

    PromptAnswer withCareful(boolean also) {
        return new PromptAnswer(yes, no, careful || also, speaker, text);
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

    /** @param numbers whether the player lets the number keys pick an answer */
    Question question(Prompt prompt, boolean numbers, long lifetimeMillis) {
        boolean call = prompt.kind() == Kind.CALL;
        // The caller's name can come after the ring.
        return new Question(prompt.line(), call && !prompt.subject().equals(prompt.kind().label) ? prompt.subject() : speaker, text,
                prompt.choices(), label(prompt, yes), label(prompt, no), careful,
                numbers && !call && prompt.kind() != Kind.REQUEUE,
                call ? Math.min(CALL_MILLIS, lifetimeMillis) : lifetimeMillis);
    }

    private static String label(Prompt prompt, int index) {
        return index < 0 ? "" : prompt.choices().get(index);
    }
}
