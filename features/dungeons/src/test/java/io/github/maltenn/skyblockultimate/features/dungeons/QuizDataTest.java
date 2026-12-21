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
    void odinQuestionSpellings() {
        // Odin quiz-answers.json keys: Hypixel spells the island both ways and wraps the glass question.
        for (var line : List.of(
                new String[]{"Which brother is on the Spiders Den?", "q_rick"},
                new String[]{"How many Fairy Souls are there in Spiders Den?", "q_souls_spiders_den"},
                new String[]{"Which of these enemies does not spawn in the Spiders Den?", "q_not_spiders_den"},
                new String[]{"How many Fairy Souls are there in Backwater Bayou?", "q_souls_backwater_bayou"},
                new String[]{"What is the name of the vendor in the Hub who sells stained", "q_glass_vendor"},
                new String[]{"What is the name of the vendor in the Hub who sells stained glass?", "q_glass_vendor"},
                new String[]{"What SkyBlock year is it?", "q_year"})) {
            assertEquals(List.of("chat.dungeon.quiz." + line[1]), questions.stream()
                    .filter(p -> p.compiled().matcher("    " + line[0]).matches())
                    .map(p -> p.key().toString()).toList(), line[0]);
        }
        assertTrue(QuizData.DONE.compiled().matcher(
                "[STATUE] Oruo the Omniscient: Player1 answered the final question correctly!").matches());
        assertTrue(QuizData.FAILED.compiled().matcher(
                "[STATUE] Oruo the Omniscient: Player1 chose the wrong answer! I shall never forget this moment of misrememberance.").matches());
    }

    @Test
    void acceptBothErasAndSharedBareCounts() {
        counts("total", 273, 295);
        counts("hub", 80, 81);
        counts("deep_caverns", 21, 22);
        for (String slug : List.of("gold_mine", "park", "end")) counts(slug, 12);
        counts("golemforge", 15);
        for (String slug : List.of("jerry", "backwater_bayou")) counts(slug, 5);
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
