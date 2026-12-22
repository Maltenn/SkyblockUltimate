package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.InstantSource;
import java.time.LocalDate;
import org.junit.jupiter.api.io.TempDir;

class WeightHistoryTest {
    @Test
    void daysAndSession(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, InstantSource.system());
        var tracker = game.kernel().services().get(Trackers.class).tracker(Id.of("mining_weight"));
        var history = new WeightHistory(tracker);
        var day = LocalDate.of(2026, 12, 1);
        assertEquals(0, history.update(day, 0, 100, 7, 0).session());
        var menu = history.update(day, 100, 200, 7, 0);
        assertEquals(100, menu.today());
        assertEquals(0, tracker.session("live"));
        history.save(200);
        history = new WeightHistory(tracker);
        assertEquals(101, history.update(day, 300, 201, 7, 1).today());
        var next = history.update(day.plusDays(1), 100000, 206, 7, 5);
        assertEquals(0, next.today());
        assertEquals(106, next.session());
        assertEquals(6, tracker.session("live"));
        for (int n = 2; n <= 10; n++) history.update(day.plusDays(n), n * 100000L, 210, 7, 0);
        assertEquals(7, history.recent().size());
        assertTrue(history.recent().getLast().contains("2026-12-05"));
        assertEquals(7, tracker.label("history").orElseThrow().lines().count());
        tracker.resetSession();
        assertEquals(0, history.update(day.plusDays(10), 1100000, 215, 7, 0).session());
    }
}
