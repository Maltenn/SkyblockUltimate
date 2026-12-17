package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.Test;

class QuizDataTest {
    private final List<TextPattern> questions = QuizData.ENTRIES.stream().map(QuizData.Entry::question).toList();
    private final List<TextPattern> answers = QuizData.ENTRIES.stream().map(QuizData.Entry::answer)
            .filter(Objects::nonNull).toList();

    @Test
    void examplesAreDistinctWithinEachFamily() {
        var keys = new HashSet<>();
        for (var pattern : QuizData.ALL) {
            assertTrue(keys.add(pattern.key()));
            assertTrue(pattern.examples().size() >= 2);
            for (String line : pattern.examples()) {
                assertTrue(pattern.compiled().matcher(line).matches(), line);
                for (var family : List.of(questions, answers)) {
                    if (family.contains(pattern)) {
                        assertEquals(List.of(pattern.key()), family.stream().filter(p -> p.compiled().matcher(line).matches())
                                .map(TextPattern::key).toList(), line);
                    }
                }
            }
        }
        for (var answer : answers) {
            assertTrue(answer.anchor().isPresent());
            assertFalse(answer.compiled().matcher("Party > Player2: ⓑ Rick").matches());
        }
    }

    @Test
    void wrappedQuestion() {
        assertTrue(questions.stream().noneMatch(p -> p.compiled().matcher("   Which villager gives you").matches()));
        assertEquals(List.of("chat.dungeon.quiz.q_rogue_sword"), questions.stream()
                .filter(p -> p.compiled().matcher("   a Rogue Sword on your first visit?").matches())
                .map(p -> p.key().toString()).toList());
    }

    @Test
    void acceptBothErasAndSharedBareCounts() {
        counts("total", 273, 295);
        counts("hub", 80, 81);
        counts("deep_caverns", 21, 22);
        for (String slug : List.of("gold_mine", "park", "end")) counts(slug, 12);
        counts("golemforge", 15);
    }

    private void counts(String slug, int... numbers) {
        var pattern = QuizData.ENTRIES.stream().filter(e -> e.slug().equals("souls_" + slug))
                .findFirst().orElseThrow().answer();
        for (int number : numbers) {
            assertTrue(pattern.compiled().matcher("ⓑ " + number).matches());
            assertTrue(pattern.compiled().matcher("  ⓒ " + number + " Fairy Souls").matches());
        }
    }
}
