package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.time.*;
import java.math.BigDecimal;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;

class FarmWeightHistoryTest {
    @Test void sessionDayAndPruning(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, InstantSource.system());
        var tracker = game.kernel().services().get(Trackers.class).tracker(Id.of("garden_weight"));
        var history = new FarmWeightHistory(tracker);
        var day = LocalDate.of(2026, 12, 1);
        assertEquals(0, history.update(day, 0, BigDecimal.TEN, 7, 0).session());
        assertEquals(2, history.update(day, 10, BigDecimal.valueOf(12), 7, 0).today());
        assertEquals(0, tracker.session("live"));
        history.save();
        history = new FarmWeightHistory(tracker);
        assertEquals(3, history.update(day, 100, BigDecimal.valueOf(13), 7, 1).today());
        var next = history.update(day.plusDays(1), 70000, BigDecimal.valueOf(14), 7, 1);
        assertEquals(0, next.today());
        assertEquals(4, next.session());
        assertEquals(2, tracker.session("live"));
        for (int i = 2; i <= 10; i++) history.update(day.plusDays(i), 70000L * i, BigDecimal.TEN, 7, 0);
        assertEquals(7, tracker.label("history").orElseThrow().lines().count());
        assertEquals("2026-12-05  10.00", history.recent().getLast());
    }
}
