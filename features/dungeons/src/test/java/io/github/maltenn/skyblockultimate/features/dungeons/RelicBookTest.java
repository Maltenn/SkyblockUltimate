package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.RelicKind.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.InstantSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RelicBookTest {
    @Test
    void separatePersistentBestsAndRollingMedian(@TempDir Path folder) {
        var tracker = ReplayHarness.withServices(folder, InstantSource.system()).services().trackers()
                .tracker(Id.of("dungeons.relics"));
        var book = new RelicBook(tracker);
        assertEquals(0, book.record(RED, 199, false).best());
        assertEquals(0, book.record(RED, 60001, false).best());
        assertEquals(0, book.record(RED, 300, true).best());
        assertEquals(new RelicBook.Result(0, 1200, 1200, true), book.record(RED, 1200, false));
        assertEquals(new RelicBook.Result(1200, 800, 1000, true), book.record(RED, 800, false));
        assertEquals(new RelicBook.Result(800, 800, 1200, true), book.record(RED, 1400, false));
        assertEquals(60000, book.record(BLUE, 60000, false).best());
        assertEquals(800, new RelicBook(tracker).record(RED, 200, true).best());
        assertTrue(book.record(RED, 200, false).improved());
        for (int i = 1; i < 20; i++) book.record(RED, 1000 + i, false);
        assertEquals(new RelicBook.Result(200, 200, 1010.5, true), book.record(RED, 1020, false));
    }
}
