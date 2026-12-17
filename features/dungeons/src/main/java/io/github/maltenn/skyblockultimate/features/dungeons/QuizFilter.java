package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.time.InstantSource;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.regex.Pattern;

/** Arrival-time view only. Dispatch may receive lines that never reached this filter. */
final class QuizFilter implements ChatFilter.Filter {
    private final Map<TextPattern, Pattern> expressions = new HashMap<>();
    private final Settings settings;
    private final InstantSource clock;
    private final BooleanSupplier active;
    private final Set<String> disabled = new HashSet<>();
    private final ArrayDeque<String> changed = new ArrayDeque<>();
    private QuizRound round = new QuizRound();
    private boolean finished;

    QuizFilter(SkyblockState game, Settings settings, InstantSource clock, BooleanSupplier active) {
        this.settings = settings;
        this.clock = clock;
        this.active = active;
        for (var pattern : QuizData.ALL) {
            try {
                expressions.put(pattern, game.compiled(pattern));
            } catch (IllegalArgumentException missing) {
                expressions.put(pattern, pattern.compiled());
            }
        }
    }

    void reset() {
        round = new QuizRound();
        changed.clear();
        finished = false;
    }

    void disable(String slug) {
        disabled.add(slug);
    }

    // Consume edits in fact order, even if several questions arrived before dispatch.
    boolean edited(String line) {
        if (!line.equals(changed.peek())) return false;
        changed.remove();
        return true;
    }

    private boolean matches(TextPattern pattern, String line) {
        return expressions.get(pattern).matcher(line).matches();
    }

    @Override
    public Decision decide(String line) {
        if (line.isEmpty() || (!Character.isWhitespace(line.charAt(0)) && "ⓐⓑⓒ".indexOf(line.charAt(0)) < 0
                && !line.startsWith("[NPC] ") && !line.startsWith("Oruo ") && !line.startsWith("Ouro "))) {
            return Decision.KEEP;
        }
        if (finished || !active.getAsBoolean()) return Decision.KEEP;
        if (matches(QuizData.STATUE, line)) {
            if (matches(QuizData.VOTE, line)) return Decision.KEEP;
            if (matches(QuizData.DONE, line) || matches(QuizData.FAILED, line)) {
                finished = true;
            } else if (matches(QuizData.CORRECT, line)) {
                round = new QuizRound();
            } else if (settings.get(Quiz.HIDE_CHATTER)) {
                return Decision.HIDE;
            }
            return Decision.KEEP;
        }
        var option = expressions.get(QuizData.OPTION).matcher(line);
        if (option.matches()) {
            return option(line, option.group("letter").charAt(0), option.group("text"));
        }
        if (round.size() == 0) {
            for (var entry : QuizData.ENTRIES) {
                if (matches(entry.question(), line)) round.question(entry.slug());
            }
        }
        return Decision.KEEP;
    }

    private Decision option(String line, char letter, String text) {
        var entry = round.entry();
        if (entry == null || round.size() == 3) return Decision.KEEP;
        boolean matched = entry.answer() != null && matches(entry.answer(), line);
        var verdict = round.verdict(matched, text, clock.instant());
        int before = round.size();
        round.option(letter, text, verdict);
        String mode = settings.get(Quiz.WRONG_OPTIONS);
        if (mode.equals("keep") || verdict != QuizRound.Verdict.WRONG || round.size() == before
                || disabled.contains(entry.slug())
                || (entry.kind() != QuizData.Kind.YEAR && round.candidates().isEmpty())) {
            return Decision.KEEP;
        }
        changed.add(line);
        return mode.equals("hide") ? Decision.HIDE : Decision.replace(letter + " " + text + " ✖");
    }
}
