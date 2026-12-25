package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RunSummaryTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, Instant::now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.prices().name("A", "Apple").lowestBin("A", 100);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "dungeon", null));
    }

    private void side(String floor, String time) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("The Catacombs (" + floor + ")"),
                GameText.of("12/14/26 m1"), GameText.of("Time Elapsed: " + time), GameText.of("Cleared: 100% (280)"))));
        game.ticks(10);
    }

    private void tab() {
        game.accept(new Facts.TabList(GameText.of(""), GameText.of(""), java.util.stream.Stream.of("Team Deaths: 2",
                "Secrets Found: 30", "Crypts: 5", "Completed Rooms: 30", "Secrets Found: 80%").map(GameText::of).toList()));
        game.ticks(10);
    }

    private void chat(String line) {
        game.accept(DungeonsTest.chat(line));
        assertEquals(List.of(), game.errors());
    }

    private String card() {
        return DungeonRun.content(values).toString();
    }

    @Test
    void oneCardAfterTheRun() {
        settings.set(DungeonStats.best("F7"), 400L);
        side("F7", "07m 00s");
        tab();
        chat(" ☠ Defeated Necron in 7m 0s");
        chat("Team Score: 287 (S)");
        assertTrue(card().contains("287 S"), card());
        assertTrue(card().contains("Secrets"), card());
        assertTrue(card().contains("6:40 · +0:20"), card());
        assertFalse(card().contains("Full speed bonus"), "nothing of the running card is left");
        game.accept(new Facts.MenuOpened(1, GameText.of("Catacombs - Floor VII"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(12, "minecraft:player_head", null, 1, GameText.of("Obsidian"),
                java.util.stream.Stream.of("Contents", "Apple", "", "FREE").map(GameText::of).toList()))));
        assertTrue(card().contains("Obsidian chest"), card());

        side("F7", "05s");
        assertTrue(values.get(RunSummary.KEY).isEmpty(), "gone with the next run");
        side("F7", "06m 00s");
        chat("Team Score: 305 (S+)");
        assertTrue(card().contains("0:40 faster"), card());
        assertFalse(card().contains("Lost"), card());
        assertEquals(360L, settings.get(DungeonStats.best("F7")));
    }

    @Test
    void aLostRunSaysSoUntilTheDefeatLine() {
        side("M3", "03m 00s");
        tab();
        chat("Team Score: 180 (B)");
        assertTrue(card().contains("Boss not beaten"), card());
        chat(" ☠ Defeated The Professor in 3m 0s");
        assertFalse(card().contains("Boss not beaten"), card());
        assertEquals(180L, settings.get(DungeonStats.best("M3")));
    }

    @Test
    void anotherRunOwesNothingToTheOneBefore() {
        side("F7", "02m 00s");
        chat("Team Score: 104 (C)");
        side("F6", "01m 00s");
        chat(" ☠ Defeated Sadan in 1m 0s");
        assertEquals(0L, settings.get(DungeonStats.best("F7")));
        assertEquals(0L, settings.get(DungeonStats.best("F6")), "not finished yet");
        chat("Team Score: 200 (B)");
        assertEquals(60L, settings.get(DungeonStats.best("F6")));
        // The boss of this run fell, but no score came: the party left.
        side("F5", "01m 00s");
        chat(" ☠ Defeated Livid in 1m 0s");
        side("F5", "10s");
        chat("Team Score: 90 (D)");
        assertEquals(0L, settings.get(DungeonStats.best("F5")));
    }

    @Test
    void timesAreKeptWithoutTheScoreFeature() {
        settings.set(Setting.toggle("dungeons.score.enabled", true), false);
        game.kernel().features().refresh();
        side("F7", "07m 00s");
        chat("Team Score: 300 (S+)");
        assertEquals(420L, settings.get(DungeonStats.best("F7")));
    }
}
