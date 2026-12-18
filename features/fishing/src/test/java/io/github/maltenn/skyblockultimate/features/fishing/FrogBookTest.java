package io.github.maltenn.skyblockultimate.features.fishing;

import static io.github.maltenn.skyblockultimate.features.fishing.TrophyTier.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.junit.jupiter.api.Test;

class FrogBookTest {
    private final FrogBook book = new FrogBook();

    @Test
    void countsAndReplacement() {
        String key = "bullfrog";
        assertEquals(new FrogBook.Catch(true, true, 1), book.caught(key, SILVER));
        assertEquals(new FrogBook.Catch(true, false, 1), book.caught(key, GOLD));
        assertEquals(new FrogBook.Catch(false, false, 2), book.caught(key, GOLD));
        assertFalse(book.found(key, GOLD));
        assertEquals(2, book.count(key, GOLD));
        assertTrue(book.found(key, DIAMOND));
        assertEquals(14, book.mask(key));
        assertEquals(3, book.cells());
        assertEquals(1, book.frogsFound());
        assertFalse(book.sync(key, Map.of(GOLD, 0L)));
        assertTrue(book.sync(key, Map.of(BRONZE, 7L, SILVER, 0L, GOLD, 0L, DIAMOND, 0L)));
        assertEquals(1, book.mask(key));
        assertEquals(7, book.total());
    }

    @Test
    void unseenFirstThenMostEmpty() {
        book.found("common_frog", GOLD);
        assertEquals("Exploding Frog", book.missing(1).getFirst().name());
        for (var frog : FrogCatalog.all()) book.found(frog.key(), BRONZE);
        assertEquals(12, book.frogsFound());
        assertEquals(13, book.cells());
        assertEquals(FrogCatalog.all().subList(1, 4), book.missing(3));
    }
}
