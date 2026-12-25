package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.DungeonsTest.chat;
import static org.junit.jupiter.api.Assertions.assertEquals;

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
    private ReplayHarness game;
    private Settings settings;
    private Values values;

    @BeforeEach
    void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().iterator().next();
        var used = module.features().stream()
                .filter(f -> Set.of("dungeons.stats", "dungeons.cleanup").contains(f.id().value())).toList();
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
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
}
