package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.RareRoom.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class RareRoomTest {
    private final List<String> lines = new ArrayList<>();
    private final List<Map<String, Object>> events = new ArrayList<>();
    private ReplayHarness game;
    private Values values;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, InstantSource.system(), new GeneratedModule().modules().getFirst());
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        values.observe(ValueKey.of("sbu.alert.line", String.class), v -> v.ifPresent(lines::add));
        game.kernel().services().get(Triggers.class).listen(Id.of("dungeon.rare_room_possible"), events::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("dungeon");
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void location(String mode) {
        game.accept(new Facts.Location("m77CK", "SKYBLOCK", null, mode, null));
    }

    private void elapsed(int seconds) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(
                GameText.of("The Catacombs (F7)"), GameText.of("Time Elapsed: " + seconds + "s"))));
    }

    private void tab(int count) {
        game.accept(DungeonsTest.tab("50", 30, 2, 1, Collections.nCopies(count, "???: [✦]").toArray(String[]::new)));
        game.ticks(10);
    }

    private void cleared() {
        assertTrue(values.get(POSSIBLE).isEmpty());
        assertTrue(values.get(DECLARED).isEmpty());
    }

    @Test
    void oneQuietLineAndTypedEvent() {
        elapsed(20);
        tab(5);
        tab(5);
        tab(6);
        assertEquals(List.of("Possible Trinity · 5 puzzles"), lines);
        assertEquals(1L, values.get(Id.of("sbu.alert.line_count")).orElseThrow());
        assertTrue(game.alerts().isEmpty(), game.alerts().toString());
        assertEquals(List.of(Map.of("room", "Trinity", "puzzles", 5L, "floor", "F7", "seconds", 20L)), events);
        assertEquals("Trinity", values.get(POSSIBLE).orElseThrow());
        assertEquals(5L, values.get(DECLARED).orElseThrow());
    }

    @Test
    void smallerCountThenLateWidget() {
        elapsed(20);
        tab(3);
        assertTrue(lines.isEmpty());
        assertTrue(events.isEmpty());
        assertEquals(3L, values.get(DECLARED).orElseThrow());
        assertTrue(values.get(POSSIBLE).isEmpty());
        elapsed(50);
        tab(6);
        assertEquals(List.of("Possible Trinity · 6 puzzles"), lines);
        assertEquals(6L, events.getFirst().get("puzzles"));
    }

    @Test
    void rejoinMidRun() {
        elapsed(20);
        tab(5);
        location("dungeon_hub");
        cleared();
        game.ticks(90);
        elapsed(200);
        location("dungeon");
        tab(5);
        tab(6);
        cleared();
        assertEquals(1, lines.size());
        assertEquals(1, events.size());
    }

    @Test
    void muteAndNextRunWithStaleTab() {
        settings.set(ALERT, false);
        elapsed(20);
        tab(5);
        assertEquals(1, events.size());
        assertTrue(lines.isEmpty());
        assertEquals("Trinity", values.get(POSSIBLE).orElseThrow());
        assertEquals(5L, values.get(DECLARED).orElseThrow());
        elapsed(1);
        tab(5);
        cleared();
        settings.set(ALERT, true);
        tab(6);
        tab(6);
        assertEquals(2, events.size());
        assertEquals(List.of("Possible Trinity · 6 puzzles"), lines);
    }

    @Test
    void profileAndDisableReleaseValues() {
        tab(5);
        assertEquals("", events.getFirst().get("floor"));
        game.kernel().events().post(new ProfileChanged(Optional.of("Apple"), "Pear"));
        tab(5);
        cleared();
        tab(6);
        assertEquals(2, events.size());
        settings.set(Setting.toggle("dungeons.rare_room.enabled", true), false);
        game.kernel().features().refresh();
        cleared();
        elapsed(10);
        tab(5);
        cleared();
        assertEquals(2, events.size());
    }

    @Test
    void lateFirstTimerClearsAnEarlierCount() {
        tab(3);
        assertEquals(3L, values.get(DECLARED).orElseThrow());
        elapsed(300);
        tab(5);
        cleared();
        assertTrue(events.isEmpty());
        assertTrue(lines.isEmpty());
    }

    @Test
    void outsideDungeon() {
        location("hub");
        tab(5);
        cleared();
        assertTrue(lines.isEmpty());
        assertTrue(events.isEmpty());
    }
}
