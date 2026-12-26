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
    void pityOnlyForTiersNeverCaught() {
        var bull = FrogCatalog.byKey("bullfrog").orElseThrow();
        var common = FrogCatalog.byKey("common_frog").orElseThrow();
        assertEquals(51, book.left(bull, GOLD));
        assertEquals(151, book.left(bull, DIAMOND));
        assertEquals(101, book.left(common, GOLD));
        assertEquals(301, book.left(common, DIAMOND));
        assertTrue(book.pity().isEmpty(), "nothing caught yet");
        for (int i = 0; i < 50; i++) book.caught("bullfrog", BRONZE);
        assertEquals("Bullfrog Gold next catch", book.pity().orElseThrow().display());
        book.caught("bullfrog", GOLD);
        assertEquals(0, book.left(bull, GOLD));
        assertEquals("Bullfrog Diamond within 100", book.pity().orElseThrow().display());
        book.unseen("bullfrog", 1);
        assertEquals(101, book.left(bull, DIAMOND), "a frog from a chest may not be a catch");
        book.doubled("bullfrog", 2);
        assertEquals(103, book.left(bull, DIAMOND), "nor may the second frog of a double catch");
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
