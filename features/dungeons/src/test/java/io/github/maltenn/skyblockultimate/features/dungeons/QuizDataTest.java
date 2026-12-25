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
            assertFalse(pattern.examples().isEmpty());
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

    /** Every question and right answer of Odin quiz-answers.json, and one wrong answer for each. */
    @Test
    void odinQuestionsFindTheirAnswer() {
        for (var row : List.of(
                "What is the status of The Watcher?|Stalker|New Necromancer",
                "What is the status of Bonzo?|New Necromancer|Stalker",
                "What is the status of Scarf?|Apprentice Necromancer|New Necromancer",
                "What is the status of The Professor?|Professor|Stalker",
                "What is the status of Thorn?|Shaman Necromancer|Master Necromancer",
                "What is the status of Livid?|Master Necromancer|Shaman Necromancer",
                "What is the status of Sadan?|Necromancer Lord|Professor",
                "What is the status of Maxor?|The Wither Lords|Necromancer Lord",
                "What is the status of Maxor, Storm, Goldor, and Necron?|The Wither Lords|Stalker",
                "Which brother is on the Spider's Den?|Rick|Pat",
                "What is the name of Rick's brother?|Pat|Rick",
                "What is the name of the vendor in the Hub who sells stained|Wool Weaver|Kat",
                "What is the name of the person that upgrades pets?|Kat|Elle",
                "What is the name of the lady of the Nether?|Elle|Kat",
                "Which villager in the Village gives you a Rogue Sword?|Jamie|Rick",
                "How many unique minions are there?|69 Minions|53 Minions",
                "How many total Fairy Souls are there?|295 Fairy Souls|209 Fairy Souls",
                "How many Fairy Souls are there in Spider's Den?|19 Fairy Souls|12 Fairy Souls",
                "How many Fairy Souls are there in The End?|12 Fairy Souls|19 Fairy Souls",
                "How many Fairy Souls are there in The Farming Islands?|20 Fairy Souls|21 Fairy Souls",
                "How many Fairy Souls are there in Crimson Isle?|29 Fairy Souls|20 Fairy Souls",
                "How many Fairy Souls are there in The Park?|12 Fairy Souls|11 Fairy Souls",
                "How many Fairy Souls are there in Jerry's Workshop?|5 Fairy Souls|7 Fairy Souls",
                "How many Fairy Souls are there in Hub?|81 Fairy Souls|79 Fairy Souls",
                "How many Fairy Souls are there in The Hub?|81 Fairy Souls|79 Fairy Souls",
                "How many Fairy Souls are there in Dungeon Hub?|7 Fairy Souls|5 Fairy Souls",
                "How many Fairy Souls are there in Deep Caverns?|22 Fairy Souls|15 Fairy Souls",
                "How many Fairy Souls are there in Golemforge?|15 Fairy Souls|22 Fairy Souls",
                "How many Fairy Souls are there in Backwater Bayou?|5 Fairy Souls|7 Fairy Souls",
                "Which of these monsters only spawns at night?|Zombie Villager|Zombie",
                "Which of these monsters only spawns at night?|Ghast|Zombie")) {
            String[] f = row.split("\\|");
            assertTrue(answer(f[0]).compiled().matcher("     ⓐ " + f[1]).matches(), row);
            assertFalse(answer(f[0]).compiled().matcher("     ⓑ " + f[2]).matches(), row);
        }
        // Here the listed names are the right ones, so none of them may be taken for a real spider or dragon.
        for (String name : List.of("Zombie Spider", "Cave Spider", "Wither Skeleton", "Dashing Spooder", "Broodfather",
                "Night Spider")) {
            assertFalse(answer("Which of these enemies does not spawn in the Spider's Den?").compiled()
                    .matcher("     ⓒ " + name).matches(), name);
        }
        for (String name : List.of("Zoomer", "Weak", "Stonk", "Holy", "Boomer", "Booger", "Older", "Elder", "Stable",
                "Professor")) {
            assertFalse(answer("Which of these is not a dragon in The End?").compiled()
                    .matcher("     ⓒ " + name + " Dragon").matches(), name);
        }
    }

    private static TextPattern answer(String question) {
        var found = QuizData.ENTRIES.stream()
                .filter(e -> e.question().compiled().matcher("     " + question).matches()).toList();
        assertEquals(1, found.size(), question);
        return found.getFirst().answer();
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
