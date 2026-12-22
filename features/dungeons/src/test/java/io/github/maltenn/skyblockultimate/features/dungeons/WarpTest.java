package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** An island change is a new connection: every feature starts again with empty fields. */
class WarpTest {
    private static final String ONE = "691d6a3b-23ea-4541-80b5-771facc73b16";
    private static final String TWO = "791d6a3b-23ea-4541-80b5-771facc73b17";
    private static final String SAVE = "Your Bonzo's Mask saved your life!";

    private Instant now = Instant.parse("2026-12-14T12:00:00Z");
    private ReplayHarness game;
    private Values values;
    private final List<String> lines = new ArrayList<>();

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        values.observe(ValueKey.of("sbu.alert.line", String.class), line -> line.ifPresent(lines::add));
        warp("mini1A", "dungeon");
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void warp(String server, String mode) {
        game.warp(server, mode, "Apple", ONE);
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void seconds(int count) {
        now = now.plusSeconds(count);
        game.ticks(20);
    }

    private List<Map<String, Object>> listen(String id) {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of(id), events::add);
        return events;
    }

    private Object value(String id) {
        return values.get(Id.of(id)).orElse(null);
    }

    @Test
    void theMaskCooldownRunsOnThroughAWarp() {
        var ready = listen("dungeon.saver_ready");
        chat(SAVE);
        assertEquals(360L, value("dungeon.saver_bonzo_seconds"));
        seconds(60);
        warp("mini2A", "dungeon_hub");
        assertEquals(300L, value("dungeon.saver_bonzo_seconds"));
        assertEquals(1L, value("dungeon.saver_procs"));
        seconds(301);
        assertEquals(1, ready.size());
        warp("mini3A", "dungeon");
        assertEquals(1, ready.size());
        chat(SAVE);
        game.warp("mini4A", "dungeon_hub", "Banana", TWO);
        assertNull(value("dungeon.saver_bonzo_seconds"));
        assertEquals(0L, value("dungeon.saver_procs"));
    }

    @Test
    void aMaskReadyLongAgoIsNoNews() {
        var ready = listen("dungeon.saver_ready");
        chat(SAVE);
        game.accept(new Facts.Connection(false));
        now = now.plusSeconds(7200);
        warp("mini2A", "hub");
        seconds(1);
        assertEquals(0, ready.size());
        assertEquals(List.of(), lines.stream().filter(l -> l.contains("ready")).toList());
    }

    @Test
    void rareRewardsCountOnInTheNextRun() {
        var rewards = listen("dungeon.rare_reward");
        chat(RareRewardPatterns.OWN.examples().getFirst());
        assertEquals(1L, value("dungeon.rare_rewards_session"));
        warp("mini2A", "dungeon_hub");
        assertEquals(1L, value("dungeon.rare_rewards_session"));
        warp("mini3A", "dungeon");
        seconds(10);
        chat(RareRewardPatterns.OWN.examples().getFirst());
        assertEquals(2L, rewards.getLast().get("count_session"));
        game.warp("mini4A", "dungeon", "Banana", TWO);
        chat(RareRewardPatterns.OWN.examples().getFirst());
        assertEquals(1L, rewards.getLast().get("count_session"));
    }

    @Test
    void aKuudraRunLeftByWarpingIsUnfinished() {
        var missed = listen("kuudra.run_unfinished");
        warp("mini2K", "kuudra");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of(" ⏣ Kuudra's Hollow (T5)"))));
        game.ticks(2);
        chat(KuudraCues.START.examples().getFirst());
        warp("mini3A", "crimson_isle");
        assertEquals(1, missed.size());
        assertEquals(1L, value("kuudra.records_unfinished"));
        warp("mini4A", "crimson_isle");
        assertEquals(1L, value("kuudra.records_unfinished"));
    }

    @Test
    void theFullCroesusIsSaidOnce() {
        for (int i = 0; i < 60; i++) game.services().triggers().fire(Id.of("dungeon.run_finished"), Map.of("floor", "F7"));
        long said = game.alerts().stream().filter(a -> a.contains("Croesus")).count();
        assertEquals(1, said);
        warp("mini2A", "dungeon_hub");
        warp("mini3A", "dungeon_hub");
        assertEquals(1, game.alerts().stream().filter(a -> a.contains("Croesus")).count());
    }
}
