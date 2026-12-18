package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.features.world.VerminBook.Kind;
import java.util.Map;

class VerminBookTest {
    private final VerminBook book = new VerminBook();

    @Test
    void absoluteValuesAndDelayedSnapshots() {
        book.snapshot(Kind.FLY, 100);
        assertEquals(0, book.session());
        book.kill(Kind.FLY, 0);
        assertEquals(101, book.lifetime(Kind.FLY));
        assertEquals(1, book.session(Kind.FLY));
        book.snapshot(Kind.FLY, 100);
        assertEquals(100, book.lifetime(Kind.FLY));
        book.snapshot(Kind.FLY, 99);
        assertEquals(100, book.total());
        book.snapshot(Kind.FLY, 99);
        assertEquals(99, book.total());
        assertEquals(1, book.session());
        var copy = new VerminBook();
        copy.restore(Kind.FLY, Long.toString(book.lifetime(Kind.FLY)));
        copy.restore(Kind.SPIDER, "bad");
        copy.restore(Kind.SILVERFISH, "-1");
        assertEquals(99, copy.total());
        assertEquals(0, copy.session());
    }

    @Test
    void partialPagesAndUnknownKinds() {
        book.bin(Map.of("Flies", 4L, "Rat", 12L), true);
        assertEquals(1, book.unknownKinds());
        assertEquals(0, book.inBin(Kind.SILVERFISH));
        assertEquals(0, book.total());
        book.bin(Map.of(), false);
        assertEquals(4, book.binTotal());
        book.bin(Map.of("Spider", 1L), true);
        assertEquals(0, book.inBin(Kind.FLY));
        assertEquals(1, book.binTotal());
        book.bin(Map.of(), true);
        assertEquals(0, book.binTotal());
    }

    @Test
    void rollingProgress() {
        book.goal(4);
        book.kill(Kind.SPIDER, 0);
        book.kill(Kind.FLY, 60000);
        assertEquals(0, book.recent(60000, 10).perHour());
        book.kill(Kind.SPIDER, 120000);
        assertEquals(2, book.left(Kind.SPIDER));
        assertEquals(1, book.leftTotal());
        assertEquals(60, book.recent(120000, 10).perHour());
        assertEquals(60, book.recent(120000, 10).etaSeconds(book.leftTotal()));
        assertEquals(2, book.recent(600000, 10).kills());
        assertEquals(0, book.recent(3720000, 60).kills());
    }
}
