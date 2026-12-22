package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PracticeBookTest {
    @Test
    void liveReaderUnderstandsSavedHistory(@TempDir Path folder) {
        var tracker = ReplayHarness.withServices(folder, InstantSource.system()).services()
                .trackers().tracker(Id.of("dungeons.term_practice"));
        var book = new PracticeBook("");
        book.record("order", 4250, 15, 14);
        book.record("order", 4000, 14, 14);
        tracker.setLabel("type.order", book.save().substring("order=".length()));
        assertEquals(book.history("order"), new TermBook(tracker).history(TermKind.ORDER));
    }

    @Test
    void historyRoundTrips() {
        var book = new PracticeBook("");
        for (int ms : List.of(4210, 5200, 5020)) book.record("order", ms, 15, 14);
        assertEquals("order=4210,,5020,5200,4210", book.save());
        book.record("section", 130000, 29, 27);
        book = new PracticeBook(book.save());
        assertEquals(4210, book.history("order").best());
        assertEquals(5020, book.history("order").median());
        assertEquals(5020, book.last("order"));
        assertEquals(130000, book.last("section"));
        assertEquals("", new PracticeBook(book.save() + ";color=x,,123").save());
        for (int i = 1; i <= 30; i++) book.record("order", 6000 + i, 14, 14);
        assertEquals(20, book.history("order").recent().size());
        assertEquals(4210, book.history("order").best());
        book.reset();
        assertEquals("", book.save());
        assertNull(book.clicks("order"));
    }
}
