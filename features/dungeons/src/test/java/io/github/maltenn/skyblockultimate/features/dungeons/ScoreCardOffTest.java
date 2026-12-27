package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonsTest.chat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** A player without the score card. The floor and the run time do not depend on it. */
class ScoreCardOffTest {
    private Path folder;
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Settings settings;
    private Values values;

    @BeforeEach
    void start(@TempDir Path folder) {
        this.folder = folder;
        // None of these publishes {@code dungeon.floor}.
        play("dungeons.stats", "dungeons.cleanup");
    }

    private void play(String... ids) {
        var module = new GeneratedModule().modules().iterator().next();
        var used = module.features().stream()
                .filter(f -> Set.of(ids).contains(f.id().value())).toList();
        game = ReplayHarness.withServices(folder, () -> now,
                new ModuleDescriptor(module.id(), module.dependsOn(), used));
        settings = game.kernel().services().get(Settings.class);
        values = game.kernel().services().get(Values.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "dungeon", null));
    }

    private void sidebar(String floor, String time) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(
                GameText.of(" ⏣ The Catacombs (" + floor + ")"), GameText.of("Time Elapsed: " + time),
                GameText.of("Cleared: 100% (300)"))));
    }

    @Test
    void aRunStillCountsForItsFloorAndItsBestTime() {
        List<Map<String, Object>> finished = new ArrayList<>();
        List<Map<String, Object>> bosses = new ArrayList<>();
        game.services().triggers().listen(Id.of("dungeon.run_finished"), finished::add);
        game.services().triggers().listen(DungeonStats.BOSS_DEFEATED, bosses::add);
        sidebar("F5", "07m 00s");
        game.accept(chat("Team Score: 300 (S+)"));
        assertEquals(420L, settings.get(DungeonStats.best("F5")));
        assertEquals("F5", finished.getFirst().get("floor"));
        assertEquals(420L, finished.getFirst().get("seconds"));
        assertEquals(List.of(Map.of("floor", "F5")), bosses);
        game.ticks(40);
        assertEquals(Optional.of(420L), values.get(DungeonStats.BEST));
    }

    @Test
    void theFloorAndTheRunTimeAreStillThere() {
        sidebar("F5", "07m 00s");
        game.ticks(10);
        assertEquals(Optional.of("F5"), values.get(DungeonRun.FLOOR));
        assertEquals(Optional.of(420L), values.get(DungeonRun.SECONDS));
        assertEquals(List.of(), game.errors());
    }

    @Test
    void theCleanEndStillStartsAtTheLastBossLine() {
        sidebar("F1", "03m 00s");
        game.accept(chat("[BOSS] Bonzo: Alright, maybe I'm just weak after all.."));
        assertEquals(Optional.of(true), values.get(DungeonCleanup.DEFEATED));
    }

    /** The chest count, the arrow check and to-dos wait for the end of a run, also without run statistics. */
    @Test
    void aRunEndsOnceWithTheStatisticsOnOrOff(@TempDir Path folder) {
        var all = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH, all);
        values = game.kernel().services().get(Values.class);
        List<Map<String, Object>> finished = new ArrayList<>();
        List<Map<String, Object>> bosses = new ArrayList<>();
        game.services().triggers().listen(Id.of("dungeon.run_finished"), finished::add);
        game.services().triggers().listen(DungeonStats.BOSS_DEFEATED, bosses::add);
        for (boolean on : List.of(true, false)) {
            game.kernel().settings().set(Setting.toggle("dungeons.stats.enabled", true), on);
            game.kernel().features().refresh();
            game.warp(on ? "mini1" : "mini2", "dungeon", "Apple", "11111111-1111-1111-1111-111111111111");
            sidebar("F5", "07m 00s");
            game.accept(chat("Team Score: 250 (B)"));
            assertEquals(1, finished.size(), "statistics on: " + on);
            assertEquals("F5", finished.getFirst().get("floor"));
            assertEquals(420L, finished.getFirst().get("seconds"));
            assertEquals(List.of(), bosses, "not proven yet");
            game.accept(chat("☠ Defeated Livid in 06m 30s"));
            assertEquals(List.of(Map.of("floor", "F5")), bosses);
            finished.clear();
            bosses.clear();
        }
        assertEquals(List.of(), game.errors());
    }

    @Test
    void theFloorIsStillKnownToEverybody() {
        play("dungeons.score", "dungeons.map", "dungeons.copilot");
        sidebar("F5", "02m 00s");
        game.ticks(10);
        settings.set(Setting.toggle("dungeons.score.enabled", true), false);
        game.kernel().features().refresh();
        game.ticks(10);
        assertEquals(Optional.empty(), values.get(DungeonCard.HOST), "the score card is off");
        assertEquals(Optional.of("F5"), values.get(DungeonRun.FLOOR));
        sidebar("F5", "02m 01s");
        game.ticks(10);
        assertEquals(Optional.of(121L), values.get(DungeonRun.SECONDS));
        settings.set(Setting.toggle("dungeons.map.enabled", true), false);
        game.kernel().features().refresh();
        assertEquals(Optional.of("F5"), values.get(DungeonRun.FLOOR), "the copilot still needs it");
        settings.set(Setting.toggle("dungeons.score.enabled", true), true);
        game.kernel().features().refresh();
        game.ticks(10);
        assertEquals(Optional.of("F5"), values.get(DungeonRun.FLOOR));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
        assertEquals(Optional.empty(), values.get(DungeonRun.FLOOR));
        assertEquals(List.of(), game.errors());
    }

    @Test
    void theCopilotStillSaysToEnterTheBoss() {
        play("dungeons.copilot");
        sidebar("F5", "04m 00s");
        game.accept(DungeonsTest.tab("100", 50, 5, 0));
        game.accept(chat("[BOSS] The Watcher: You have proven yourself. You may pass."));
        for (int i = 0; i < 40; i++) {
            now = now.plusMillis(50);
            game.ticks(1);
        }
        assertEquals(Optional.of("Enter the boss"), values.get(DungeonCopilot.TEXT));
    }

    /** Switched off in the HUD editor, not in the settings: the feature runs on, and nobody draws the parts but they. */
    @Test
    void theBloodRoomShowsOnItsOwnOnceTheScoreCardIsOffTheHud() {
        var screen = new RunScreen(folder);
        var hud = screen.game.hud();
        Id score = Id.of("dungeons.score");
        screen.enter("77CK", "F5");
        screen.tab(2, 4, 0, 0);
        screen.start();
        screen.seconds(3);
        screen.say("The BLOOD DOOR has been opened!", "[BOSS] The Watcher: Oh.. hello?");
        screen.seconds(3);
        assertTrue(screen.card("dungeons.score").contains("Blood"), screen.cards.toString());
        assertEquals("", screen.card("dungeons.blood"));

        hud.layout().put(null, score, hud.defaultLayout(score).withHidden(true));
        screen.seconds(3);
        assertEquals("", screen.card("dungeons.score"));
        assertTrue(screen.card("dungeons.blood").contains("Blood"), screen.cards.toString());

        hud.layout().put(null, score, hud.defaultLayout(score));
        screen.seconds(3);
        assertTrue(screen.card("dungeons.score").contains("Blood"), screen.cards.toString());
        assertEquals("", screen.card("dungeons.blood"));
    }
}
