package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Insert;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Range;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Span;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.time.InstantSource;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.regex.Pattern;

/** Arrival-time view only. Dispatch may receive lines that never reached this filter. */
final class QuizFilter implements ChatFilter.Filter {
    static final int RIGHT = 0x55FF55, WRONG = 0xFF5555;
    private final Map<TextPattern, Pattern> expressions = new HashMap<>();
    private final SkyblockState game;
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
        this.game = game;
    }

    /** Looked up when a line needs it: most dungeon runs have no quiz. */
    private Pattern compiled(TextPattern pattern) {
        return expressions.computeIfAbsent(pattern, p -> PuzzleSupport.compiled(game, p));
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
        return compiled(pattern).matcher(line).matches();
    }

    @Override
    public Decision decide(String line) {
        if (line.isEmpty()) return Decision.KEEP;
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
        var option = compiled(QuizData.OPTION).matcher(line);
        if (option.matches()) {
            return option(line, option.group("letter").charAt(0), option.group("text"),
                    option.start("text"), option.end("text"));
        }
        if (round.size() == 0) {
            for (var entry : QuizData.ENTRIES) {
                if (matches(entry.question(), line)) round.question(entry.slug());
            }
        }
        return Decision.KEEP;
    }

    private Decision option(String line, char letter, String text, int start, int end) {
        var entry = round.entry();
        if (entry == null || round.size() == 3) return Decision.KEEP;
        boolean matched = entry.answer() != null && matches(entry.answer(), line);
        var verdict = round.verdict(matched, text, clock.instant());
        int before = round.size();
        boolean othersWrong = before == 2 && round.candidates().isEmpty();
        round.option(letter, text, verdict);
        String mode = settings.get(Quiz.WRONG_OPTIONS);
        if (mode.equals("keep") || round.size() == before || disabled.contains(entry.slug())) return Decision.KEEP;
        if (verdict == QuizRound.Verdict.RIGHT) {
            // Never green while a second option could also turn out right.
            boolean only = othersWrong || entry.kind() == QuizData.Kind.FIXED && !entry.counts();
            return only && mode.equals("dim") ? tint(line, start, end, RIGHT, " ✔") : Decision.KEEP;
        }
        if (verdict != QuizRound.Verdict.WRONG) return Decision.KEEP;
        boolean answered = entry.kind() == QuizData.Kind.YEAR || !round.candidates().isEmpty();
        // Removing a line needs the answer first. A colour keeps the click, so a name we know is enough,
        // unless all three would be wrong: then our data is out of date.
        if (!answered && (mode.equals("hide") || entry.counts() || before == 2)) return Decision.KEEP;
        changed.add(line);
        return mode.equals("hide") ? Decision.HIDE : tint(line, start, end, WRONG, " ✖");
    }

    /** The same line with its click, the option in another colour and a sign behind it. */
    static Decision tint(String line, int start, int end, int rgb, String sign) {
        var ranges = new ArrayList<Range>();
        if (start > 0) ranges.add(Range.keep(0, start));
        ranges.add(new Range(start, end, "", rgb, -1));
        if (end < line.length()) ranges.add(Range.keep(end, line.length()));
        return new Decision(false, Optional.empty(), List.of(), Optional.empty(),
                List.of(new Insert(end, List.of(new Span(sign, rgb, false)), Optional.empty())), ranges);
    }
}
