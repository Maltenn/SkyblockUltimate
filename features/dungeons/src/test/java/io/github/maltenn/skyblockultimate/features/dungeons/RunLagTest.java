package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.ServerHeartbeat;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RunLagTest {
    private static final String PROFILE = "00000000-0000-0000-0000-000000000001";
    private static final String MORT = "[NPC] Mort: Here, I found this map when I first entered the dungeon.";
    private ReplayHarness game;
    private Values values;
    private long now = 1_000_000, beats;

    @BeforeEach
    void setup(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        game.warp("mini1", "dungeon", "Apple", PROFILE);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    /** Client ticks of 50 ms, with a server tick every {@code gap} ms. */
    private void play(int millis, int gap) {
        for (int at = 50; at <= millis; at += 50) {
            now += 50;
            if (at % gap == 0) game.kernel().events().post(new ServerHeartbeat(++beats, now));
            game.ticks(1);
        }
    }

    private void chat(String line) {
        game.accept(DungeonsTest.chat(line));
    }

    private double lag() {
        return values.get(DungeonStats.LAG).orElseThrow();
    }

    private String card() {
        return DungeonRun.content(values).toString();
    }

    @Test
    void aSlowServerIsNamedAfterTheRun() {
        play(1_000, 50);
        chat(MORT);
        play(10_000, 50);
        assertEquals(0, lag(), 0.11);
        play(10_000, 100);
        assertEquals(5, lag(), 0.6, "read once a second");
        chat("Team Score: 300 (S+)");
        assertEquals(5, lag(), 0.11);
        assertTrue(card().contains("Server lag"), card());
        assertTrue(card().contains("5.0s lost"), card());
        play(10_000, 100);
        assertEquals(5, lag(), 0.11, "the run is over");
        chat(MORT);
        play(3_000, 50);
        assertEquals(0, lag(), 0.11, "the next run starts at zero");
    }

    @Test
    void aSmoothOrUnseenRunSaysNothing() {
        play(1_000, 50);
        chat(MORT);
        play(10_000, 50);
        chat("Team Score: 300 (S+)");
        assertFalse(card().contains("Server lag"), card());
        game.warp("mini2", "dungeon", "Apple", PROFILE);
        assertTrue(values.get(DungeonStats.LAG).isEmpty());
        // Joined late: Mort's line never came.
        play(10_000, 100);
        chat("Team Score: 300 (S+)");
        assertTrue(values.get(DungeonStats.LAG).isEmpty());
        assertFalse(card().contains("Server lag"), card());
    }

    @Test
    void withoutServerTimeItStaysUnknown() {
        chat(MORT);
        now += 5_000;
        game.ticks(40);
        assertTrue(values.get(DungeonStats.LAG).isEmpty());
    }
}
