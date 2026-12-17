package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import static io.github.maltenn.skyblockultimate.features.fishing.TrophyCollection.Rank.*;
import static io.github.maltenn.skyblockultimate.features.fishing.TrophyTier.*;

import java.util.Map;
import org.junit.jupiter.api.Test;

class TrophyCollectionTest {
    private final TrophyCollection book = new TrophyCollection();

    @Test
    void catchesAndCorrections() {
        assertEquals(new TrophyCollection.Catch(true, true, 1), book.caught("moldfin", SILVER));
        assertEquals(new TrophyCollection.Catch(false, false, 2), book.caught("moldfin", SILVER));
        assertEquals(new TrophyCollection.Catch(true, false, 1), book.caught("moldfin", GOLD));
        assertTrue(book.sync("moldfin", Map.of(BRONZE, 95L)));
        assertEquals(1, book.cells());
        assertEquals("Moldfin Gold in 5", book.pity().orElseThrow().display());
        assertTrue(book.sync("moldfin", Map.of(BRONZE, 589L, GOLD, 1L)));
        assertEquals("Moldfin Diamond in 10", book.pity().orElseThrow().display());
        assertTrue(book.sync("moldfin", Map.of(DIAMOND, 1L)));
        assertFalse(book.sync("moldfin", Map.of(DIAMOND, 1L, GOLD, 0L)));
        assertEquals(1, book.total("moldfin"));
    }

    @Test
    void ranksAndBait() {
        assertEquals(NONE, book.rank());
        var missing = book.missing(NOVICE, 18);
        assertEquals("Sulphur Skitter", missing.getFirst().name());
        assertEquals("Golden Fish", missing.get(16).name());
        assertEquals("Mana Ray", missing.getLast().name());
        assertTrue(book.keep("obfuscated_1").isPresent());
        assertTrue(book.keep("obfuscated_2").isPresent());
        book.keepBait(false);
        assertTrue(book.keep("obfuscated_1").isEmpty());
        book.keepBait(true);
        book.caught("obfuscated_2", BRONZE);
        assertTrue(book.keep("obfuscated_1").isEmpty());
        book.missing(NOVICE, 14).forEach(f -> book.caught(f.key(), BRONZE));
        assertEquals(NOVICE, book.rank());
        assertTrue(book.keep("obfuscated_1").isPresent());
        TrophyCatalog.all().forEach(f -> book.caught(f.key(), f.key().equals("moldfin") ? GOLD : SILVER));
        assertEquals(ADEPT, book.rank());
        assertEquals(1, book.progress(EXPERT));
        TrophyCatalog.all().forEach(f -> book.caught(f.key(), GOLD));
        assertEquals(EXPERT, book.rank());
        TrophyCatalog.all().forEach(f -> book.caught(f.key(), DIAMOND));
        assertEquals(MASTER, book.rank());
        assertEquals(NONE, book.next());
        assertTrue(book.keep("obfuscated_2").isEmpty());
        assertTrue(book.pity().isEmpty());
    }
}
