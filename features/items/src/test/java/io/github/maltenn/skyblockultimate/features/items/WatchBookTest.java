package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.items.WatchBook.Gain;
import io.github.maltenn.skyblockultimate.features.items.WatchBook.Options;
import java.util.List;
import org.junit.jupiter.api.Test;

class WatchBookTest {
    private final WatchBook book = new WatchBook();
    private final Options options = new Options(60, 1, 10);

    private Gain coal(long delta, long stored) {
        return new Gain("Coal", "COAL", delta, stored, "");
    }

    private WatchBook.Outcome gain(long time, long n, long stored) {
        return book.onSummary(List.of(coal(n, stored)), time, options, false);
    }

    @Test
    void cooldownAndMinimumKeepTheWholeBacklog() {
        book.configure(WatchList.parse("Coal"), options);
        assertEquals(4, gain(0, 4, 4).notices().getFirst().plain());
        assertTrue(gain(30000, 4, 8).notices().isEmpty());
        var next = gain(60000, 4, 12).notices().getFirst();
        assertEquals(8, next.plain());
        assertTrue(next.held());
        var min = new Options(0, 5, 10);
        assertTrue(book.onSummary(List.of(coal(4, 16)), 90000, min, false).notices().isEmpty());
        assertEquals(5, book.onSummary(List.of(coal(1, 17)), 91000, min, false).notices().getFirst().plain());
    }

    @Test
    void netAndCrossingsOnlyOnce() {
        book.configure(WatchList.parse("Coal quiet +5 =10"), options);
        var first = book.onSummary(List.of(coal(8, 9), coal(-3, 9)), 0, options, true);
        assertTrue(first.uncertain());
        assertEquals(5, first.gains().getFirst().item().delta());
        assertEquals(5, first.notices().getFirst().multiple());
        var next = gain(1, 11, 20);
        assertEquals(1, next.notices().size());
        assertEquals(15, next.notices().getFirst().multiple());
        assertEquals(10, next.notices().getFirst().goal());
        assertTrue(gain(2, 1, 21).notices().isEmpty());
        assertTrue(gain(3, -13, 8).gains().isEmpty());
        assertEquals(10, gain(4, 2, 10).notices().getFirst().goal());
        assertTrue(book.onSummary(List.of(coal(3, 10), coal(-3, 10)), 5, options, false).gains().isEmpty());
    }

    @Test
    void newlyResolvedIdKeepsCountsAndWindowChangesRecoverSamples() {
        var list = WatchList.parse("Coal quiet +10");
        book.configure(list, options);
        book.onSummary(List.of(new Gain("Coal", "", 6, 6, "+")), 0, options, false);
        assertEquals(10, gain(60000, 4, 10).notices().getFirst().multiple());
        var coal = list.entries().getFirst();
        assertEquals(600, book.status(coal).rate());
        assertFalse(book.due(600000));
        assertTrue(book.due(600001));
        book.tick(670000);
        assertEquals(0, book.status(coal).rate());
        book.configure(list, new Options(60, 1, 30));
        book.tick(670000);
        assertEquals(600, book.status(coal).rate());
    }

    @Test
    void stallNeedsARealRateAndRearmsAfterRecovery() {
        book.configure(WatchList.parse("Coal quiet <120/h"), options);
        gain(0, 1, 1);
        gain(60000, 1, 2);
        assertTrue(book.tick(600001).isEmpty());
        book.active(false);
        assertTrue(book.tick(670000).isEmpty());
        book.active(true);
        assertEquals(0, book.tick(680000).getFirst().rate());
        assertTrue(book.tick(690000).isEmpty());
        gain(700000, 1, 3);
        gain(760000, 1, 4);
        assertEquals(90, gain(820000, 1, 5).notices().getFirst().rate());
        gain(830000, 50, 55);
        book.islandChanged();
        assertTrue(book.tick(1500000).isEmpty());
    }
}
