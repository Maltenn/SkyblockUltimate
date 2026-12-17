package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

final class QuizYear {
    /** Source: Skyblocker Trivia.java; OBSERVED */
    static final TextPattern YEAR = TextPattern.of("chat.dungeon.quiz.year_value",
            "(?:Year +)?(?<year>\\d+)", "Year 123", "123");

    static Set<Integer> candidates(Instant now) {
        Set<Integer> years = new HashSet<>();
        for (int offset : new int[]{-60, 0, 60}) {
            years.add(SkyblockCalendar.at(now.plusSeconds(offset)).year());
        }
        return years;
    }

    static boolean matches(Instant now, String text) {
        var match = YEAR.compiled().matcher(text.strip());
        if (!match.matches()) return false;
        try {
            return candidates(now).contains(Integer.parseInt(match.group("year")));
        } catch (NumberFormatException ignored) {
            return false;
        }
    }

    private QuizYear() {}
}
