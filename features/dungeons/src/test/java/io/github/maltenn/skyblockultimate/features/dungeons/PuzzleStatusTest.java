package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.PuzzleStatus.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class PuzzleStatusTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private final List<Map<String, Object>> solves = new ArrayList<>();
    private final List<Map<String, Object>> losses = new ArrayList<>();
    private final List<Map<String, Object>> clears = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, InstantSource.system(), new GeneratedModule().modules().getFirst());
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        var triggers = game.kernel().services().get(Triggers.class);
        triggers.listen(Id.of("dungeon.puzzle_solved"), solves::add);
        triggers.listen(Id.of("dungeon.puzzle_lost"), losses::add);
        triggers.listen(Id.of("dungeon.puzzles_cleared"), clears::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "dungeon", null));
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void elapsed(int seconds) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(
                GameText.of("The Catacombs (F7)"), GameText.of("Time Elapsed: " + seconds + "s"))));
    }

    private void tab(String... rows) {
        game.accept(DungeonsTest.tab("50", 30, 2, 1, rows));
        game.ticks(10);
    }

    private String card() {
        return values.get(CARD).orElseThrow().toString();
    }

    @Test
    void wholeModule() {
        elapsed(25);
        game.ticks(10);
        assertTrue(values.get(CARD).isEmpty());
        assertTrue(values.get(TOTAL).isEmpty());
        tab("Water Board: [✦]", "Tic-Tac-Toe: [✦]", "Quiz: [✦]");
        assertEquals(3L, values.get(TOTAL).orElseThrow());
        assertEquals(3L, values.get(OPEN).orElseThrow());
        assertEquals("open", values.get(STATE).orElseThrow());
        assertEquals("Water Board, Tic-Tac-Toe, Quiz", values.get(NAMES).orElseThrow());
        for (var label : List.of("3 open", "Water Board", "Tic-Tac-Toe", "Quiz")) assertTrue(card().contains(label));
        tab("Water Board: [✔] (Alex)", "Tic-Tac-Toe: [✦]", "Quiz: [✦]");
        assertEquals("1/3", values.get(DungeonRun.PUZZLES).orElseThrow());
        assertEquals(List.of(Map.of("puzzle", "Water Board", "player", "Alex", "seconds", 25L)), solves);
        game.accept(DungeonsTest.chat(PuzzlePatterns.LOST.examples().getFirst()));
        assertEquals("has_failed", values.get(STATE).orElseThrow());
        assertEquals("Webhead1104", losses.getFirst().get("player"));
        tab("Water Board: [✔] (Alex)", "Tic-Tac-Toe: [✖]", "Quiz: [✦]");
        assertEquals(1, losses.size());
        assertEquals(1, solves.size());
        game.accept(DungeonsTest.chat(PuzzlePatterns.QUIZ_LOST.examples().getFirst()));
        assertEquals("Quiz", losses.getLast().get("puzzle"));
        assertEquals(2L, values.get(FAILED).orElseThrow());
        assertTrue(clears.isEmpty());
        elapsed(1);
        game.ticks(10);
        assertTrue(values.get(CARD).isEmpty());
        assertTrue(values.get(STATE).isEmpty());
    }

    @Test
    void settingsAndCompletion() {
        settings.set(BEFORE_RUN, false);
        tab("Tic Tac Toe: [✦]");
        assertTrue(values.get(CARD).isEmpty());
        settings.set(BEFORE_RUN, true);
        assertTrue(card().contains("1 open"));
        settings.set(BEFORE_RUN, false);
        elapsed(10);
        assertTrue(card().contains("1 open"));
        game.accept(DungeonsTest.chat(PuzzlePatterns.TTT.examples().getFirst()));
        assertEquals("all_done", values.get(STATE).orElseThrow());
        tab("Tic Tac Toe: [✔]");
        assertEquals(List.of(Map.of("seconds", 10L)), clears);
        assertEquals(1, solves.size());
        assertTrue(card().contains("Player1"));
        settings.set(WHO, false);
        assertFalse(card().contains("Player1"));
        settings.set(HUD, false);
        assertTrue(values.get(CARD).isEmpty());
        assertEquals(1L, values.get(SOLVED).orElseThrow());
        settings.set(HUD, true);
        settings.set(HIDE_DONE, true);
        elapsed(39);
        assertTrue(card().contains("Tic Tac Toe"));
        elapsed(40);
        assertFalse(card().contains("Tic Tac Toe"));
        assertTrue(card().contains("All done"));
        game.accept(new Facts.Location("hub", "SKYBLOCK", null, "hub", null));
        assertTrue(values.get(CARD).isEmpty());
        assertTrue(values.get(TOTAL).isEmpty());
    }

    @Test
    void shiftedTabAndChat() {
        elapsed(12);
        var padding = Collections.nCopies(30, GameText.of("Other"));
        var lines = new ArrayList<>(padding);
        lines.add(GameText.of("Puzzles: (3)"));
        lines.add(GameText.of("Higher Or Lower: [✦]"));
        lines.add(GameText.of("Three Weirdos: [✦]"));
        lines.addAll(padding);
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, lines));
        game.ticks(10);
        assertTrue(card().contains("2 of 3 read"));
        // The Blaze wording has no reference yet (chat.dungeon.blaze_loss is UNVERIFIED).
        game.accept(DungeonsTest.chat("PUZZLE FAIL! Player1 killed a Blaze in the wrong order! Yikes!"));
        game.accept(DungeonsTest.chat("PUZZLE SOLVED! Alex wasn't fooled by Baxter! Good job!"));
        assertEquals("Higher Or Lower", losses.getFirst().get("puzzle"));
        assertEquals("Alex", solves.getFirst().get("player"));
        String unknown = "PUZZLE FAIL! Bob did something odd!";
        game.accept(DungeonsTest.chat(unknown));
        assertEquals("", losses.getLast().get("puzzle"));
        assertEquals(unknown, losses.getLast().get("text"));
        assertEquals(2L, values.get(TOTAL).orElseThrow());
        settings.set(Setting.toggle("dungeons.puzzle_status.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(values.get(TOTAL).isEmpty());
        assertTrue(values.get(CARD).isEmpty());
    }

    @Test
    void resetsAndUnknownStates() {
        elapsed(15);
        tab("Water Board: [~]");
        assertTrue(card().contains("unknown"));
        assertTrue(clears.isEmpty());
        game.kernel().events().post(new ProfileChanged(Optional.of("Apple"), "Pear"));
        assertTrue(values.get(CARD).isEmpty());
        tab("Three Weirdos: [✦]");
        game.accept(DungeonsTest.chat("PUZZLE FAIL! Player2 was fooled by Evan!"));
        assertEquals(1, losses.size());
        assertEquals("Three Weirdos", losses.getFirst().get("puzzle"));
        // Boss entry is the same run: results and names stay.
        game.accept(DungeonsTest.chat(SplitCues.ENTRY.examples().getFirst()));
        assertTrue(card().contains("Player2 failed"));
        assertEquals(1L, values.get(FAILED).orElseThrow());
        tab("Quiz: [✦]");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("The Catacombs (F6)"))));
        assertTrue(values.get(TOTAL).isEmpty());
    }
}
