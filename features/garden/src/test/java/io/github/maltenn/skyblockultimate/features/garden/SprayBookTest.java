package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SprayBookTest {
    private final Instant now = Instant.parse("2026-12-16T12:00:00Z");
    private final SprayBook book = new SprayBook();

    @Test
    void heldTimeCountsFromSwap() {
        book.sprayed("6", "Dung", now, book.minutes(now));
        assertEquals(1800, book.get("6").left(now));
        book.hold("JUICY_SPRAYONATOR", now.minusSeconds(90));
        book.hold("HOE", now);
        book.hold("PICKAXE", now.plusSeconds(2));
        assertEquals(45, book.minutes(now.plusSeconds(5)));
        assertEquals(30, book.minutes(now.plusSeconds(6)));
        book.hold("SALTY_SPRAYONATOR", now.plusSeconds(7));
        assertEquals(60, book.minutes(now.plusSeconds(70)));
    }

    @Test
    void correctionsAndWasher() {
        book.sprayed("6", "Dung", now, 30);
        book.sprayed("7", "Jelly", now, 30);
        book.tab("6", "Compost", 720, now);
        assertEquals(720, book.get("6").left(now));
        book.tab("6", "None", 0, now);
        assertFalse(book.plots().containsKey("6"));
        assertEquals(1, book.plots().size());
        book.drank("max", now, 3600);
        book.drank("regular", now, 3600);
        book.washed();
        assertTrue(book.plots().isEmpty());
        assertEquals("max", book.get("").material());
    }

    @Test
    void warnsOnceAndRearms() {
        book.sprayed("6", "Dung", now, 30);
        assertTrue(book.soon(now.plusSeconds(1679), 120).isEmpty());
        assertEquals(1, book.soon(now.plusSeconds(1680), 120).size());
        assertTrue(book.soon(now.plusSeconds(1681), 120).isEmpty());
        book.tab("6", "Dung", 300, now.plusSeconds(1682));
        assertEquals(1, book.soon(now.plusSeconds(1862), 120).size());
        assertEquals(1, book.expired(now.plusSeconds(1982)).size());
        assertTrue(book.expired(now.plusSeconds(1983)).isEmpty());
        book.sprayed("6", "Dung", now.plusSeconds(2000), 2);
        assertEquals(1, book.soon(now.plusSeconds(2001), 120).size());
    }

    @Test
    void restoresAndPrunes(@TempDir Path folder) {
        var harness = ReplayHarness.withServices(folder, () -> now);
        var tracker = harness.kernel().services().get(Trackers.class).tracker(Id.of("garden.sprays"));
        book.sprayed("6", "Dung", now, 1);
        book.sprayed("Rose Garden", "Jelly", now, 30);
        book.drank("max", now, 3600);
        book.save(tracker);
        var copy = new SprayBook();
        assertTrue(copy.load(tracker, now.plusSeconds(61)).containsKey("6"));
        assertTrue(tracker.label("spray.6").isEmpty());
        assertEquals(1, copy.plots().size());
        assertEquals("Jelly", copy.get("Rose Garden").material());
        assertEquals("max", copy.get("").material());
        assertTrue(copy.load(tracker, now.plusSeconds(62)).isEmpty());
    }
}
