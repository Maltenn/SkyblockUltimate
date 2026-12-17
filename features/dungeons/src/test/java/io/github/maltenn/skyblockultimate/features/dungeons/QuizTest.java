package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonsTest.tab;
import static io.github.maltenn.skyblockultimate.features.dungeons.Quiz.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class QuizTest {
    private static final String NPC = "[NPC] Oruo the Omniscient: ";
    private static final String[] RICK = {"   Which brother lives in the Spider's Den?", "  ⓐ Bob", "  ⓑ Rick", "  ⓒ Pat"};
    private static final String NEXT = NPC + "Question 1 answered correctly!";
    private final Instant now = Instant.ofEpochSecond(SkyblockCalendar.EPOCH_SECOND + 499 * SkyblockCalendar.YEAR_SECONDS + 300);
    private ReplayHarness harness;
    private Values values;
    private Settings settings;
    private int baseline;
    private List<Map<String, Object>> answers;

    @BeforeEach
    void start(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().stream()
                .map(m -> new ModuleDescriptor(m.id(), m.dependsOn(), m.features().stream()
                        .filter(f -> f.id().equals(Id.of("dungeons.quiz"))).toList()))
                .toArray(ModuleDescriptor[]::new));
        values = harness.kernel().services().get(Values.class);
        settings = harness.kernel().services().get(Settings.class);
        answers = listen("answer");
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        location("hub");
        baseline = harness.chat().activePatterns();
        location("dungeon");
    }

    private List<Map<String, Object>> listen(String name) {
        List<Map<String, Object>> events = new ArrayList<>();
        harness.services().triggers().listen(Id.of("dungeon.quiz_" + name), events::add);
        return events;
    }

    private void location(String island) {
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    private List<Decision> burst(String... lines) {
        var decisions = Arrays.stream(lines).map(line -> harness.services().chatFilter().decide(line)).toList();
        for (String line : lines) harness.accept(new Facts.Chat(GameText.of(line), false));
        harness.ticks(1);
        return decisions;
    }

    @AfterEach
    void noErrors() {
        assertEquals(List.of(), harness.errors());
    }

    @Test
    void statueWarningIsChatterAndVotesStayVisible() {
        settings.set(HIDE_CHATTER, true);
        String statue = "[STATUE] Oruo the Omniscient: ";
        assertTrue(burst(statue + "Answer incorrectly, and your moment of ineptitude will live on for generations.")
                .getFirst().hide());
        burst(RICK);
        assertEquals(1, answers.size());
        assertTrue(burst(statue + "Alex thinks the answer is  ⓑ Rick! Lock in your party's answer in my Chamber!",
                statue + "Alex answered Question #1 correctly!", statue + "Yikes").stream().allMatch(Decision::keeps));
    }

    @Test
    void keepsClicksByDefaultAndPublishesOnce() {
        assertTrue(burst(RICK).stream().allMatch(Decision::keeps));
        burst("Other chat", RICK[3]);
        assertEquals(List.of("chat [SBU] Quiz ✔ ⓑ Rick"), harness.alerts());
        assertEquals("rick", values.get(QUESTION).orElseThrow());
        assertEquals("answer", values.get(STATE).orElseThrow());
        assertEquals("ⓑ Rick", values.get(ANSWER).orElseThrow());
        assertEquals(1L, values.get(ROUND).orElseThrow());
        assertEquals(List.of(Map.of("letter", "ⓑ", "text", "Rick", "source", "data", "question", "rick")), answers);
        assertEquals("ⓑ Rick", values.get(CARD).orElseThrow().label());
        settings.set(HUD, false);
        assertTrue(values.get(CARD).isEmpty());
        settings.set(HUD, true);
        assertTrue(values.get(CARD).isPresent());
    }

    @Test
    void dimOnlyAfterRightAndHideOnlyChatter() {
        settings.set(WRONG_OPTIONS, "dim");
        settings.set(HIDE_CHATTER, true);
        assertTrue(burst(NPC + "Greetings, travellers!").getFirst().hide());
        assertEquals(List.of(Decision.KEEP, Decision.KEEP, Decision.KEEP, Decision.replace("ⓒ Pat ✖")), burst(RICK));
        assertTrue(burst(NEXT).getFirst().keeps());
        assertEquals(2L, values.get(ROUND).orElseThrow());
        assertTrue(values.get(ANSWER).isEmpty());
        settings.set(WRONG_OPTIONS, "hide");
        var decisions = burst("  Which SkyBlock year is it?", "  ⓐ Year 499", "  ⓑ 500", "  ⓒ 501");
        assertEquals(List.of(Decision.KEEP, Decision.HIDE, Decision.KEEP, Decision.HIDE), decisions);
        assertEquals("clock", answers.getLast().get("source"));
        assertEquals("ⓑ 500", values.get(ANSWER).orElseThrow());
    }

    @Test
    void staleNumbersOrMissingQuestionNeverGuess() {
        var unknown = listen("unknown");
        settings.set(WRONG_OPTIONS, "dim");
        burst("  How many Fairy Souls are in the Hub?", "  ⓐ 80", "  ⓑ 81", "  ⓒ 82");
        assertEquals("unsure", values.get(STATE).orElseThrow());
        assertTrue(harness.alerts().getLast().endsWith("Quiz: unsure, ⓐ or ⓑ"));
        burst(NEXT);
        assertTrue(burst("  Who invented clouds?", "  ⓐ Rick", "  ⓑ Pat", "  ⓒ Bob").stream().allMatch(Decision::keeps));
        assertEquals("unknown", values.get(STATE).orElseThrow());
        assertTrue(harness.alerts().getLast().endsWith("Quiz: answer not known"));
        settings.set(UNKNOWN_LINE, false);
        assertTrue(burst(NPC + "Question 2 answered correctly!", RICK[0], "  ⓐ Joe", "  ⓑ Bob", "  ⓒ Pat")
                .stream().allMatch(Decision::keeps));
        assertEquals(2, harness.alerts().size());
        assertEquals(3, unknown.size());
        assertTrue(answers.isEmpty());
    }

    @Test
    void warnsOncePerPlayerPerQuestion() {
        var warnings = listen("vote_wrong");
        burst(RICK);
        String wrong = NPC + "Player2 picked ⓐ Bob! Press the button to confirm.";
        settings.set(HIDE_CHATTER, true);
        assertTrue(burst(wrong, wrong, NPC + "Player1 picked ⓑ Rick!").stream().allMatch(Decision::keeps));
        assertEquals("Player2 picked ⓐ, answer ⓑ", values.get(ValueKey.of("sbu.alert.line", String.class)).orElseThrow());
        assertEquals(List.of(Map.of("player", "Player2", "picked", "ⓐ", "answer", "ⓑ")), warnings);
        burst(NEXT);
        burst(RICK);
        burst(wrong);
        assertEquals(2, warnings.size());
    }

    @Test
    void overrideCanDisagreeWithAnAlreadyDimmedLine() {
        var mismatch = listen("mismatch");
        settings.set(WRONG_OPTIONS, "dim");
        // setOverrides requires the declared examples to stay valid. The live Rick is on a different letter.
        assertTrue(harness.chat().setOverrides(Map.of(Id.of("chat.dungeon.quiz.a_rick"),
                "\\s*(?:[ⓐⓒ] Rick|[ⓐⓑⓒ] Pat)")).isEmpty());
        assertEquals(Decision.replace("ⓒ Pat ✖"), burst(RICK).getLast());
        assertEquals("ⓒ Pat", values.get(ANSWER).orElseThrow());
        assertEquals(List.of(Map.of("question", "rick")), mismatch);
        assertTrue(harness.alerts().getLast().endsWith("Quiz data changed: answer is ⓒ Pat"));
        burst(NEXT);
        assertTrue(burst(RICK).stream().allMatch(Decision::keeps));
        assertEquals(1, mismatch.size());
    }

    @Test
    void dispatchAloneHandlesWrappedAndTruncatedOptions() {
        for (String line : List.of("  Which of the following", "  is not an End Dragon?",
                "  ⓐ Old Dragon", "  ⓑ Professor Dragon", "Next chat line")) {
            harness.accept(new Facts.Chat(GameText.of(line), false));
        }
        assertEquals("exclude", answers.getFirst().get("source"));
        assertEquals("ⓑ Professor Dragon", values.get(ANSWER).orElseThrow());
    }

    @Test
    void tabGatesAndFinishesOnce() {
        var done = listen("done");
        harness.accept(tab("10", 2, 1, 0, "Blaze: [✦]"));
        harness.ticks(5);
        burst(RICK);
        cleared();
        harness.accept(tab("10", 2, 1, 0, "Quiz: [✦]"));
        harness.ticks(5);
        burst(RICK);
        assertTrue(values.get(CARD).isPresent());
        harness.accept(tab("10", 2, 1, 0, "Quiz: [✔]"));
        harness.ticks(5);
        burst(NPC + "All three questions answered correctly!");
        burst(RICK);
        cleared();
        assertEquals(1, done.size());
        assertEquals(1, answers.size());
    }

    @Test
    void restartIgnoresStaleTabAndAllowsANewPuzzle() {
        var done = listen("done");
        sidebar("2m 30s");
        harness.accept(tab("10", 2, 1, 0, "Quiz: [✦]"));
        burst(RICK);
        burst(NPC + "You passed my test!");
        cleared();
        assertEquals(1, done.size());
        sidebar("0m 01s");
        burst(RICK);
        assertEquals(2, answers.size());
        assertEquals(1L, values.get(ROUND).orElseThrow());
    }

    private void sidebar(String time) {
        harness.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of(" ⏣ The Catacombs (F7)"), GameText.of("Time Elapsed: " + time))));
    }

    @Test
    void failureAndExitReleaseState() {
        var failed = listen("failed");
        burst(RICK);
        burst(NPC + "Incorrect answer!");
        cleared();
        assertEquals(1, failed.size());
        location("hub");
        location("dungeon");
        burst(RICK);
        assertTrue(values.get(ANSWER).isPresent());
        location("hub");
        cleared();
        assertEquals(baseline, harness.chat().activePatterns());
    }

    private void cleared() {
        for (var key : List.of(ANSWER, QUESTION, ROUND, STATE, CARD)) assertTrue(values.get(key).isEmpty());
    }
}
