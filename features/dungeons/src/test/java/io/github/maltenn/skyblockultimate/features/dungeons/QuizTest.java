package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonsTest.tab;
import static io.github.maltenn.skyblockultimate.features.dungeons.Quiz.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.testkit.SafeMarks;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class QuizTest {
    private static final String NPC = "[NPC] Oruo the Omniscient: ";
    private static final String[] RICK = {"   Which brother lives in the Spider's Den?", "  ⓐ Bob", "  ⓑ Rick", "  ⓒ Pat"};
    private static final String NEXT = NPC + "Question 1 answered correctly!";
    private Instant now = Instant.ofEpochSecond(SkyblockCalendar.EPOCH_SECOND + 499 * SkyblockCalendar.YEAR_SECONDS + 300);
    private ReplayHarness harness;
    private Values values;
    private Settings settings;
    private int baseline;
    private ValuePublisher<RoomInfo> rooms;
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

    private static Decision wrong(String line) {
        return QuizFilter.tint(line, line.indexOf(' ', 3) + 1, line.length(), QuizFilter.WRONG, " ✖");
    }

    private static Decision right(String line) {
        return QuizFilter.tint(line, line.indexOf(' ', 3) + 1, line.length(), QuizFilter.RIGHT, " ✔");
    }

    @Test
    void keepLeavesChatAlone() {
        settings.set(WRONG_OPTIONS, "keep");
        assertTrue(burst(RICK).stream().allMatch(Decision::keeps));
    }

    @Test
    void anOddOneOutTurnsGreenOnlyWhenTheOthersAreKnown() {
        String[] first = {"  Which is not an End Dragon?", "  ⓐ Boomer Dragon", "  ⓑ Old Dragon", "  ⓒ Wise Dragon"};
        assertEquals(List.of(Decision.KEEP, Decision.KEEP, wrong(first[2]), wrong(first[3])), burst(first));
        burst(NEXT);
        String[] last = {first[0], "  ⓐ Old Dragon", "  ⓑ Wise Dragon", "  ⓒ Boomer Dragon"};
        assertEquals(List.of(Decision.KEEP, wrong(last[1]), wrong(last[2]), right(last[3])), burst(last));
    }

    @Test
    void countsDownToEachQuestion() {
        harness.accept(tab("10", 2, 1, 0, "Quiz: [✦]"));
        harness.ticks(5);
        burst("[STATUE] Oruo the Omniscient: I am Oruo the Omniscient. I have lived many lives. I have learned all there is to know.");
        assertEquals(11.0, values.get(NEXT_IN).orElseThrow());
        assertEquals("Next in 11.0s", values.get(CARD).orElseThrow().label());
        now = now.plusMillis(9_000);
        harness.ticks(2);
        assertEquals(2.0, values.get(NEXT_IN).orElseThrow());
        burst(RICK);
        harness.ticks(2);
        assertTrue(values.get(NEXT_IN).isEmpty());
        assertEquals("ⓑ Rick", values.get(CARD).orElseThrow().label());
        burst(NEXT, "[STATUE] Oruo the Omniscient: 2 questions left... Then you will have proven your worth to me!");
        assertEquals(5.0, values.get(NEXT_IN).orElseThrow());
        assertEquals(2, values.get(CARD).orElseThrow().number());
        // The question never came: back to plain waiting.
        now = now.plusMillis(6_000);
        harness.ticks(2);
        assertTrue(values.get(NEXT_IN).isEmpty());
        assertEquals("", values.get(CARD).orElseThrow().label());
        assertFalse(values.get(CARD).orElseThrow().render().toString().contains("Waiting"));
        burst("[STATUE] Oruo the Omniscient: One more question!");
        assertEquals(5.0, values.get(NEXT_IN).orElseThrow());
        harness.accept(tab("10", 2, 1, 0, "Quiz: [✖]"));
        harness.ticks(5);
        assertTrue(values.get(NEXT_IN).isEmpty());
    }

    private void room(String name, RoomFrame frame) {
        if (rooms == null) rooms = values.publish(DungeonRooms.INFO);
        rooms.set(new RoomInfo(name, "puzzle", "1x1", Set.of(0), frame));
    }

    private List<Shape> shapes() {
        return harness.services().worldShapes().shapes();
    }

    @Test
    void marksTheButtonOnceTheRotationIsKnown() {
        room("Quiz", null);
        burst(RICK);
        assertTrue(shapes().isEmpty());
        room("Quiz", new RoomFrame(-170, 82, -200, 90));
        // Skyblocker's NE rule: x = corner - z, z = corner + x.
        var outline = assertInstanceOf(Shape.Outline.class, shapes().getFirst());
        assertEquals(new Box(new Vec3(-179, 69, -185), new Vec3(-178, 71, -184)).grow(.15), outline.box());
        assertFalse(outline.throughWalls());
        assertEquals("ⓑ Rick", assertInstanceOf(Shape.Label.class, shapes().getLast()).text());
        SafeMarks.check(harness, QuizFilter.RIGHT, Tone.SUCCESS);
        settings.set(BUTTON, false);
        assertTrue(shapes().isEmpty());
        settings.set(BUTTON, true);
        assertEquals(3, shapes().size());
        room("Blaze", new RoomFrame(-170, 82, -200, 90));
        assertTrue(shapes().isEmpty());
        room("Quiz", new RoomFrame(-200, 82, -200, 0));
        assertEquals(new Vec3(-185.15, 68.85, -191.15), ((Shape.Outline) shapes().getFirst()).box().min());
        burst(NEXT);
        assertTrue(shapes().isEmpty());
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
        var decisions = burst(RICK);
        assertEquals(List.of(Decision.KEEP, wrong(RICK[1]), right(RICK[2]), wrong(RICK[3])), decisions);
        // A layout keeps the line and its click. Only a replacement or hiding loses it.
        assertTrue(decisions.subList(1, 4).stream().allMatch(Decision::decorates));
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
    void coloursInPlaceAndHidesOnlyAfterTheAnswer() {
        settings.set(HIDE_CHATTER, true);
        assertTrue(burst(NPC + "Greetings, travellers!").getFirst().hide());
        assertEquals(List.of(Decision.KEEP, wrong(RICK[1]), right(RICK[2]), wrong(RICK[3])), burst(RICK));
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
        // Neither count may turn green, but the third fits none.
        assertEquals(List.of(Decision.KEEP, Decision.KEEP, Decision.KEEP, wrong("  ⓒ 82")),
                burst("  How many Fairy Souls are in the Hub?", "  ⓐ 80", "  ⓑ 81", "  ⓒ 82"));
        assertEquals("unsure", values.get(STATE).orElseThrow());
        assertTrue(harness.alerts().getLast().endsWith("Quiz: not sure, ⓐ or ⓑ"));
        burst(NEXT);
        assertTrue(burst("  Who invented clouds?", "  ⓐ Rick", "  ⓑ Pat", "  ⓒ Bob").stream().allMatch(Decision::keeps));
        assertEquals("unknown", values.get(STATE).orElseThrow());
        assertEquals("Answer not known", values.get(CARD).orElseThrow().label());
        assertTrue(harness.alerts().getLast().endsWith("Quiz: answer not known"));
        settings.set(UNKNOWN_LINE, false);
        String[] outdated = {NPC + "Question 2 answered correctly!", RICK[0], "  ⓐ Joe", "  ⓑ Bob", "  ⓒ Pat"};
        assertEquals(List.of(Decision.KEEP, Decision.KEEP, wrong(outdated[2]), wrong(outdated[3]), Decision.KEEP), burst(outdated));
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
        assertEquals("Player2 picked ⓐ, the answer is ⓑ", values.get(ValueKey.of("sbu.alert.line", String.class)).orElseThrow());
        assertEquals(List.of(Map.of("player", "Player2", "picked", "ⓐ", "answer", "ⓑ")), warnings);
        burst(NEXT);
        burst(RICK);
        burst(wrong);
        assertEquals(2, warnings.size());
    }

    @Test
    void overrideCanDisagreeWithAnAlreadyDimmedLine() {
        var mismatch = listen("mismatch");
        // setOverrides requires the declared examples to stay valid. The live Rick is on a different letter.
        assertTrue(harness.chat().setOverrides(Map.of(Id.of("chat.dungeon.quiz.a_rick"),
                "\\s*(?:[ⓐⓒ] Rick|[ⓐⓑⓒ] Pat)")).isEmpty());
        assertEquals(wrong(RICK[3]), burst(RICK).getLast());
        assertEquals("ⓒ Pat", values.get(ANSWER).orElseThrow());
        assertEquals(List.of(Map.of("question", "rick")), mismatch);
        assertTrue(harness.alerts().getLast().endsWith("Quiz correction: the answer is ⓒ Pat"));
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

    @Test
    void aDraftOpensTheFailedRoomAgain() {
        harness.accept(tab("10", 2, 1, 0, "Quiz: [✦]"));
        harness.ticks(5);
        burst(RICK);
        burst(NPC + "Incorrect answer!");
        harness.accept(tab("11", 2, 1, 0, "Quiz: [✦]"));
        harness.ticks(5);
        burst(RICK);
        cleared();
        harness.accept(tab("12", 2, 1, 0, "Quiz: [✖] (Bob)"));
        harness.ticks(5);
        harness.accept(tab("13", 2, 1, 0, "Quiz: [✦]"));
        harness.ticks(5);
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

    /** Turning the built-in alert off is what a player with an own rule for it does. */
    @Test
    void aWrongPickStillFiresForOwnRulesWithTheLineOff() {
        var warnings = listen("vote_wrong");
        settings.set(VOTE_CHECK, false);
        burst(RICK);
        burst(NPC + "Player2 picked ⓐ Bob! Press the button to confirm.");
        assertEquals(1, warnings.size());
        assertTrue(values.get(ValueKey.of("sbu.alert.line", String.class)).filter(l -> l.contains("picked")).isEmpty());
    }
}
