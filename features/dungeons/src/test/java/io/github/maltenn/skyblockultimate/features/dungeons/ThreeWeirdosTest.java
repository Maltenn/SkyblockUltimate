package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonsTest.chat;
import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonsTest.tab;
import static io.github.maltenn.skyblockultimate.features.dungeons.ThreeWeirdos.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.testkit.SafeMarks;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ThreeWeirdosTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, InstantSource.fixed(Instant.EPOCH),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "dungeon", null));
    }

    private void bodies() {
        List<Facts.SeenEntity> entities = new ArrayList<>();
        int x = 0;
        for (String npc : List.of("Hope", "Baxter", "Mira")) {
            int z = x == 2 ? 1 : 0;
            entities.add(new Facts.SeenEntity(x+1, Facts.SeenEntity.MOB, null, x, 64, z, 0.6, 1.8));
            entities.add(new Facts.SeenEntity(x+2, Facts.SeenEntity.NAME_TAG, npc, x, 66, z, 0.5, 1.975));
            x += 2;
        }
        game.accept(new Facts.Entities("Me", 0, 64, 0, entities));
    }

    private void open() {
        game.accept(tab("10", 2, 1, 0, "Three Weirdos: [✦]"));
        game.ticks(5);
        assertEquals("open", values.get(STATE).orElseThrow());
        assertEquals(0L, values.get(HEARD).orElseThrow());
    }

    private void solve() {
        game.accept(chat("[NPC] Hope: Baxter has it."));
        game.accept(chat("[NPC] Mira: The reward is in Baxter's chest."));
        game.accept(chat("[NPC] Baxter: It isn't in my chest!"));
        assertEquals("Baxter", values.get(CHEST).orElseThrow());
        assertEquals("solved", values.get(STATE).orElseThrow());
        assertEquals(3L, values.get(HEARD).orElseThrow());
        assertEquals("Baxter", values.get(CANDIDATES).orElseThrow());
    }

    private void cleared() {
        assertTrue(values.get(STATE).isEmpty());
        assertTrue(values.get(CHEST).isEmpty());
        assertTrue(values.get(HEARD).isEmpty());
        assertTrue(values.get(CANDIDATES).isEmpty());
        assertTrue(game.services().worldShapes().shapes().isEmpty());
    }

    @Test
    void marksAlertsSettingsAndExit() {
        List<Map<String, Object>> events = new ArrayList<>();
        game.services().triggers().listen(Id.of("dungeon.weirdos_solved"), events::add);
        open();
        bodies();
        solve();
        solve();
        assertEquals(List.of(Map.of("npc", "Baxter", "heard", 2L, "loose", "false")), events);
        assertEquals(List.of("chat [SBU] Three Weirdos: open Baxter's chest"), game.alerts());
        var shapes = game.services().worldShapes().shapes();
        assertEquals(9, shapes.size());
        SafeMarks.check(game, 0x55FF55, Tone.SUCCESS);
        SafeMarks.check(game, 0xFF5555, Tone.DANGER);
        assertEquals(6, shapes.stream().filter(s -> s instanceof Shape.Outline o && !o.throughWalls()
                || s instanceof Shape.Label l && !l.throughWalls()).count(), "walls hide the three people and their words");
        assertEquals(1, shapes.stream().filter(s -> s instanceof Shape.Outline o && o.filled()).count());
        assertEquals(2, shapes.stream().filter(s -> s instanceof Shape.Label l && l.text().equals("Not here")).count());
        assertTrue(DungeonRun.content(values).toString().contains("Weirdos"));
        settings.set(HUD, false);
        assertFalse(DungeonRun.content(values).toString().contains("Weirdos"));
        settings.set(MARK_WRONG, false);
        assertEquals(3, game.services().worldShapes().shapes().size());
        settings.set(MARK_CHEST, false);
        assertEquals(2, game.services().worldShapes().shapes().size());
        settings.set(MARK_WORLD, false);
        assertTrue(game.services().worldShapes().shapes().isEmpty());
        settings.set(MARK_WORLD, true);
        game.accept(new Facts.Location("hub", "SKYBLOCK", null, "hub", null));
        cleared();
    }

    @Test
    void referenceTablesAreDisjoint() {
        for (String line : CluePatterns.ANSWER.examples()) {
            assertFalse(CluePatterns.WRONG.compiled().matcher(line).matches(), line);
            assertTrue(CluePatterns.CLUE.compiled().matcher(line).matches(), line);
        }
        for (String line : CluePatterns.WRONG.examples()) {
            assertFalse(CluePatterns.ANSWER.compiled().matcher(line).matches(), line);
            assertTrue(CluePatterns.CLUE.compiled().matcher(line).matches(), line);
        }
    }

    @Test
    void hypixelAnswerLineNamesTheHolder() {
        open();
        bodies();
        // Lines as Skyblocker ThreeWeirdos.java and Odin WeirdosSolver.kt read them.
        game.accept(chat("[NPC] Hope: One of us is telling the truth!"));
        game.accept(chat("[NPC] Mira: The reward isn't in any of our chests."));
        assertEquals("Mira", values.get(CHEST).orElseThrow());
        assertEquals("solved", values.get(STATE).orElseThrow());
        assertEquals("chat [SBU] Three Weirdos: open Mira's chest", game.alerts().getLast());
    }

    @Test
    void twoHypixelWrongLinesLeaveTheThird() {
        open();
        bodies();
        game.accept(chat("[NPC] Hope: They are both lying, the reward is in my chest!"));
        assertTrue(values.get(CHEST).isEmpty());
        assertEquals("Baxter or Mira", values.get(CANDIDATES).orElseThrow());
        game.accept(chat("[NPC] Baxter: Hope is telling the truth and the reward is in his chest."));
        assertEquals("Mira", values.get(CHEST).orElseThrow());
        assertEquals("solved", values.get(STATE).orElseThrow());
    }

    @Test
    void namedRowExpandsPartialEvidenceAndFourthSpeakerEvictsOldest() {
        open();
        game.accept(chat("[NPC] Baxter: Both of them are truthful and Mira has it."));
        bodies();
        assertEquals("Baxter or Hope", values.get(CANDIDATES).orElseThrow());
        assertEquals(2, game.services().worldShapes().shapes().stream()
                .filter(s -> s instanceof Shape.Label l && l.text().equals("Maybe")).count());
        game.accept(chat("[NPC] Mira: I'm telling the truth."));
        game.accept(chat("[NPC] Hope: I'm telling the truth."));
        game.accept(chat("[NPC] Evan: I'm telling the truth."));
        assertEquals(3L, values.get(HEARD).orElseThrow());
        assertEquals("Evan or Hope or Mira", values.get(CANDIDATES).orElseThrow());
    }

    @Test
    void latestWinsAndUnknownDoesNotContribute() {
        open();
        game.accept(chat("[NPC] Guide: Welcome!"));
        game.accept(chat("Party > [NPC] Hope: Baxter has it."));
        assertEquals("open", values.get(STATE).orElseThrow());
        game.accept(chat("[NPC] Hope: Baxter has it."));
        game.accept(chat("[NPC] Hope: Baxter has it, and oranges are blue."));
        assertEquals("unknown_line", values.get(STATE).orElseThrow());
        assertEquals(0L, values.get(HEARD).orElseThrow());
        solve();
        game.accept(chat("[NPC] Hope: Mira has it."));
        assertEquals("Mira", values.get(CHEST).orElseThrow());
        game.accept(tab("10", 2, 1, 0, "Three Weirdos: [✔]"));
        game.ticks(5);
        cleared();
    }

    @Test
    void beforeTabRequiresBodiesThenFailureClears() {
        var lines = Lines.of(game);
        game.accept(chat("[NPC] Hope: Baxter has it."));
        cleared();
        bodies();
        solve();
        game.accept(chat("PUZZLE FAIL! Alex was fooled by Baxter!"));
        cleared();
        game.ticks(1);
        assertEquals(1, java.util.Collections.frequency(lines, "Puzzle failed"));
    }

    @Test
    void solvedChatAndStaleTab() {
        open();
        bodies();
        solve();
        game.accept(chat("PUZZLE SOLVED! Alex wasn't fooled by Baxter!"));
        game.accept(tab("11", 3, 1, 0, "Three Weirdos: [✦]"));
        game.ticks(10);
        cleared();
    }

    @Test
    void aDraftOpensTheFailedRoomAgain() {
        open();
        bodies();
        solve();
        game.accept(chat("PUZZLE FAIL! Alex was fooled by Baxter!"));
        game.accept(tab("11", 3, 1, 0, "Three Weirdos: [✖] (Alex)"));
        game.ticks(5);
        cleared();
        open();
        bodies();
        solve();
    }

    @Test
    void conflictAndRelaxedResult() {
        List<Map<String, Object>> events = new ArrayList<>();
        game.services().triggers().listen(Id.of("dungeon.weirdos_conflict"), events::add);
        open();
        game.accept(chat("[NPC] Hope: None of our chests have it."));
        game.accept(chat("[NPC] Mira: None of our chests have it."));
        game.accept(chat("[NPC] Mira: None of our chests have it."));
        assertEquals("conflict", values.get(STATE).orElseThrow());
        assertEquals(List.of(Map.of("heard", 2L)), events);
        game.accept(chat("[NPC] Baxter: Baxter is lying and it isn't in Hope's chest."));
        assertEquals("solved_loose", values.get(STATE).orElseThrow());
        assertTrue(DungeonRun.content(values).toString().contains("Hope?"));
        assertEquals(2, game.alerts().size());
        assertTrue(game.alerts().getLast().contains("best guess"));
        game.accept(tab("10", 2, 1, 0, "Three Weirdos: [✖]"));
        game.ticks(5);
        cleared();
    }

    @Test
    void newRunAndOtherPuzzles() {
        sidebar(20);
        open();
        solve();
        sidebar(1);
        cleared();
        game.accept(tab("10", 2, 1, 0, "Water Board: [✦]"));
        bodies();
        game.accept(chat("[NPC] Hope: Baxter has it."));
        cleared();
    }

    private void sidebar(int seconds) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(
                GameText.of("The Catacombs (F7)"), GameText.of("Time Elapsed: " + seconds + "s"))));
    }
}
