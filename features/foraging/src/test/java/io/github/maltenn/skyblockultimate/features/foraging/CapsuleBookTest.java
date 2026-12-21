package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CapsuleBookTest {
    @Test void rollingHistoryAndPermanentEscape(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> Instant.EPOCH);
        var tracker = game.kernel().services().get(Trackers.class).tracker(Id.of("foraging_capsule"));
        var book = new CapsuleBook(tracker);
        assertEquals("one_two_s", CapsuleBook.slug("One-Two’s"));
        assertDoesNotThrow(() -> book.get("..&!"));
        for (int i = 1; i <= 21; i++) {
            book.thrown("Bug");
            book.record(new CapsuleRun.Result("Bug", CapsuleRun.Outcome.CAUGHT, i, 1));
            assertEquals(i >= 5, book.get("Bug").sure());
        }
        var stats = new CapsuleBook(tracker).get("Bug");
        assertEquals(21, stats.caught());
        assertEquals(21, stats.thrown());
        assertEquals(20, stats.samples());
        assertEquals(11.5, stats.meanMillis());
        assertEquals(0, book.get("Other").caught());
        book.record(new CapsuleRun.Result("Bug", CapsuleRun.Outcome.ESCAPED, 22, 1));
        assertFalse(book.get("Bug").sure());
        assertEquals(1, book.get("Bug").escaped());
        tracker.setLabel("times_bug", "1,2,broken");
        assertEquals(0, book.get("Bug").samples());
        assertTrue(game.errors().isEmpty());
    }
}
