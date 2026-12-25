package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonsTest.chat;
import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonsTest.tab;
import static io.github.maltenn.skyblockultimate.features.dungeons.TicTacToe.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.testkit.SafeMarks;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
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

class TicTacToeTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private final List<Map<String, Object>> events = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, InstantSource.fixed(Instant.EPOCH),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.services().triggers().listen(Id.of("dungeon.tictactoe_your_move"), events::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, "dungeon", null));
    }

    private void scan(String marks) {
        var entities = new ArrayList<SeenEntity>();
        for (int i = 0; i < marks.length(); i++) {
            boolean button = marks.charAt(i) == '.';
            entities.add(new SeenEntity(i, button ? SeenEntity.BUTTON : SeenEntity.MAP_FRAME,
                    button ? null : "map:" + marks.charAt(i), i % 3, 66 - i / 3, 0, 0, 0));
        }
        game.accept(new Facts.Entities("Me", 1, 64, 5, entities));
    }

    private List<Shape> shapes() {
        return game.services().worldShapes().shapes();
    }

    private void cleared() {
        assertTrue(values.get(STATE).isEmpty());
        assertTrue(values.get(MOVE).isEmpty());
        assertTrue(values.get(OUTCOME).isEmpty());
        assertTrue(shapes().isEmpty());
    }

    @Test
    void turnTriggerAndIncompleteScan() {
        scan("a........");
        scan("a........");
        assertEquals("your_move", values.get(STATE).orElseThrow());
        assertEquals("center", values.get(MOVE).orElseThrow());
        assertEquals("draw", values.get(OUTCOME).orElseThrow());
        assertTrue(DungeonRun.content(values).toString().contains("Tic Tac Toe"));
        assertEquals(2, shapes().size());
        var mark = assertInstanceOf(Shape.Outline.class, shapes().getFirst());
        assertEquals(Box.block(1, 65, 0).grow(-0.05), mark.box());
        assertTrue(mark.filled());
        assertFalse(mark.throughWalls());
        assertEquals("Draw", assertInstanceOf(Shape.Label.class, shapes().getLast()).text());
        SafeMarks.check(game, 0x55FF55, Tone.SUCCESS);
        scan("a.......");
        cleared();
        scan("a........");
        assertEquals(List.of(Map.of("move", "center", "outcome", "draw")), events);
        assertTrue(game.alerts().isEmpty());
        scan("a...b....");
        assertEquals("waiting", values.get(STATE).orElseThrow());
        assertTrue(values.get(MOVE).isEmpty());
        assertTrue(shapes().isEmpty());
        scan("aa..b....");
        assertEquals("Block", assertInstanceOf(Shape.Label.class, shapes().getLast()).text());
        assertEquals("top_right", values.get(MOVE).orElseThrow());
        assertEquals(2, events.size());
        scan("abb......");
        assertEquals("unknown", values.get(STATE).orElseThrow());
        assertTrue(values.get(OUTCOME).isEmpty());
        assertTrue(shapes().isEmpty());
    }

    @Test
    void settingsAndLeaving() {
        scan("....a....");
        settings.set(LABEL, false);
        assertEquals(1, shapes().size());
        settings.set(ALTERNATIVES, true);
        settings.set(THROUGH_WALLS, true);
        assertEquals(4, shapes().size());
        assertTrue(shapes().stream().allMatch(s -> s instanceof Shape.Outline o && o.throughWalls()));
        assertEquals(1, shapes().stream().filter(s -> s instanceof Shape.Outline o && o.filled()).count());
        assertEquals(1, events.size());
        game.accept(new Facts.Location("hub", "SKYBLOCK", null, "hub", null));
        scan("a........");
        cleared();
    }

    @Test
    void tabCompletionStopsFurtherReads() {
        game.accept(tab("10", 2, 1, 0, "Tic Tac Toe: [✦]"));
        scan("a........");
        assertFalse(shapes().isEmpty());
        game.accept(tab("10", 2, 1, 0, "Tic Tac Toe: [✔]"));
        game.ticks(5);
        cleared();
        scan("a........");
        cleared();
    }

    @Test
    void aFailedRoomOpensAgainOnlyThroughTheTab() {
        game.accept(tab("10", 2, 1, 0, "Water Board: [✦]"));
        scan("a........");
        assertFalse(shapes().isEmpty());
        game.accept(tab("10", 2, 1, 0, "Tic Tac Toe: [✖]"));
        game.ticks(5);
        cleared();
        scan("a........");
        cleared();
        // Somebody used Architect's First Draft.
        game.accept(tab("11", 3, 1, 0, "Tic Tac Toe: [✦]"));
        game.ticks(5);
        scan("a........");
        assertEquals("your_move", values.get(STATE).orElseThrow());
        assertFalse(shapes().isEmpty());
    }

    @Test
    void onlyNamedFailureStopsReading() {
        game.accept(chat("PUZZLE FAIL! Alex was fooled by Baxter!"));
        scan("a........");
        assertFalse(shapes().isEmpty());
        game.accept(chat("PUZZLE FAIL! Alex lost Tic-Tac-Toe!"));
        scan("a........");
        cleared();
    }

    @Test
    void bossStopsReading() {
        scan("a........");
        game.accept(chat("[BOSS] Bonzo: Gratz for making it this far..."));
        scan("a........");
        cleared();
    }

    @Test
    void terminalStates() {
        scan("a........");
        scan("aaa.bb...");
        assertEquals("lost", values.get(STATE).orElseThrow());
        assertTrue(shapes().isEmpty());
        scan("bbbaa.a..");
        assertEquals("won", values.get(STATE).orElseThrow());
        scan("abaabbbaa");
        assertEquals("draw", values.get(STATE).orElseThrow());
        assertTrue(values.get(MOVE).isEmpty());
        assertTrue(shapes().isEmpty());
    }
}
