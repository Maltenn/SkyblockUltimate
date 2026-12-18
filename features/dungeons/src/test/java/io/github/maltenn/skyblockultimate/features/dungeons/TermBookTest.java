package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.dungeons.TermKind.ORDER;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.InstantSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

class TermBookTest {
    private TermBook book;
    private Tracker tracker;

    @BeforeEach
    void setup(@TempDir Path folder) {
        tracker = ReplayHarness.withServices(folder, InstantSource.system()).services().trackers()
                .tracker(Id.of("dungeons.term_times"));
        book = new TermBook(tracker);
    }

    @Test
    void independentBestsAndMedian() {
        assertFalse(book.terminal(ORDER, 900, 15.0).improved());
        assertTrue(book.terminal(ORDER, 800, 16.0).improved());
        assertEquals(850, book.history(ORDER).median());
        assertFalse(book.terminal(ORDER, 1100, null).improved());
        assertEquals(900, book.history(ORDER).median());
        assertEquals(15.0, book.history(ORDER).ticks());
        for (long ms = 1000; ms < 1020; ms++) book.terminal(ORDER, ms, null);
        var history = book.history(ORDER);
        assertEquals(20, history.recent().size());
        assertEquals(1019, history.recent().getFirst());
        assertEquals(1009.5, history.median());
        assertEquals(800, history.best());
    }

    @Test
    void damagedAndOutOfBounds() {
        tracker.setLabel("type.order", "300,NaN,500");
        assertEquals(0, book.history(ORDER).best());
        tracker.setLabel("type.order", "300,,oops");
        book.terminal(ORDER, 299, null);
        book.terminal(ORDER, 120001, null);
        assertTrue(book.history(ORDER).recent().isEmpty());
        book.terminal(ORDER, 120000, null);
        assertTrue(book.terminal(ORDER, 300, null).improved());
        assertNull(book.history(ORDER).ticks());
    }

    @Test
    void separateFloors() {
        tracker.setLabel("section.F7.1", "broken");
        assertFalse(book.section("F7", 1, 12000).improved());
        assertTrue(book.section("F7", 1, 11000).improved());
        assertFalse(book.section("M7", 1, 13000).improved());
        assertEquals(11000, book.best("F7", 1));
        assertEquals(13000, book.best("M7", 1));
        book.section("M7", 2, -1);
        assertEquals(0, book.best("M7", 2));
    }
}
