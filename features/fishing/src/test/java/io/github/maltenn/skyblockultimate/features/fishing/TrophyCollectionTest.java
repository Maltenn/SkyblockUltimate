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
        // Hypixel's rule: after 100 catches without a Gold the next one is it, so 95 leave six, not five.
        assertEquals("Moldfin Gold within 6", book.pity().orElseThrow().display());
        assertTrue(book.sync("moldfin", Map.of(BRONZE, 589L, GOLD, 1L)));
        assertEquals("Moldfin Diamond within 11", book.pity().orElseThrow().display());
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
        // Owning a tier does not end its count: a Gold or Diamond only starts it again.
        assertEquals(1, book.since("moldfin", GOLD));
        assertEquals("Blobfish", book.pity().orElseThrow().fish().name());
        assertEquals(100, book.pity().orElseThrow().left());
    }

    @Test
    void aGoldOrDiamondStartsOnlyItsOwnCountAgain() {
        for (int i = 0; i < 100; i++) book.caught("vanille", BRONZE);
        assertEquals("Vanille Gold next catch", book.pity().orElseThrow().display());
        book.caught("vanille", GOLD);
        assertEquals(101, book.left("vanille", GOLD));
        assertEquals(500, book.left("vanille", DIAMOND));
        assertEquals("Vanille Diamond within 500", book.pity().orElseThrow().display(), "a tier still missing goes first");
        book.caught("vanille", DIAMOND);
        assertEquals(100, book.left("vanille", GOLD));
        assertEquals(601, book.left("vanille", DIAMOND));
        assertEquals("Vanille Gold within 100", book.pity().orElseThrow().display());
    }

    @Test
    void aCountPastTheRuleSaysNothing() {
        book.sync("vanille", Map.of(BRONZE, 101L));
        assertEquals(0, book.left("vanille", GOLD));
        assertEquals("Vanille Diamond within 500", book.pity().orElseThrow().display());
    }

    @Test
    void odgerAddsWhatWasMissedAndNeverTooMuch() {
        book.sync("vanille", Map.of(BRONZE, 20L));
        assertEquals(81, book.left("vanille", GOLD));
        book.caught("vanille", GOLD);
        book.sync("vanille", Map.of(BRONZE, 30L, GOLD, 1L));
        // This said 10 before, but the ten missed catches may have come between Odger's last reading and the Gold.
        assertEquals(0, book.since("vanille", GOLD), "the Gold came after the last reading, so nothing is sure");
        assertEquals(31, book.since("vanille", DIAMOND));
        book.sync("vanille", Map.of(BRONZE, 35L, GOLD, 1L));
        assertEquals(5, book.since("vanille", GOLD), "no Gold since the last reading, so all five came after it");
        book.sync("vanille", Map.of(BRONZE, 60L, GOLD, 2L));
        assertEquals(0, book.since("vanille", GOLD), "a Gold the mod did not see may have been the last catch");
        assertEquals(62, book.since("vanille", DIAMOND));
        book.sync("vanille", Map.of(BRONZE, 63L, GOLD, 2L));
        assertEquals(3, book.since("vanille", GOLD), "but what is missed from now on came after it");
    }

    @Test
    void catchesFromBeforeTheGoldAreNotAddedToIt() {
        for (int i = 0; i < 5; i++) book.caught("vanille", BRONZE);
        book.caught("vanille", GOLD);
        book.sync("vanille", Map.of(BRONZE, 95L, GOLD, 1L));
        assertEquals(101, book.left("vanille", GOLD), "90 older catches, and not 11");
        book.sync("vanille", Map.of(BRONZE, 95L, GOLD, 1L));
        book.caught("vanille", BRONZE);
        assertEquals(100, book.left("vanille", GOLD));
    }

    @Test
    void aDoubleCatchIsOneTowardsACertainTier() {
        assertEquals(new TrophyCollection.Catch(true, true, 2), book.caught("vanille", BRONZE, 2));
        assertEquals(2, book.total("vanille"));
        assertEquals(1, book.since("vanille", GOLD));
        book.sync("vanille", Map.of(BRONZE, 2L));
        assertEquals(1, book.since("vanille", GOLD), "Odger counting two fish says nothing new");
        book.sync("vanille", Map.of(BRONZE, 1L));
        assertEquals(0, book.since("vanille", GOLD));
    }
}
