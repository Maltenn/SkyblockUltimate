package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.foraging.BoxBook.Rules;
import io.github.maltenn.skyblockultimate.features.foraging.ShardLevels.Rarity;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class BoxBookTest {
    private final BoxBook book = new BoxBook();
    private final Rules rules = new Rules(0, "", true, true, -1);
    private final BoxShard bat = shard("Bat", 1, 3, Rarity.COMMON, false, false);
    private final BoxShard snake = shard("Snake", 2, 9, Rarity.EPIC, false, true);

    private BoxShard shard(String name, int page, long owned, Rarity rarity, boolean locked, boolean maxed) {
        return new BoxShard(name, ShardIds.productId(name), owned, maxed ? 10 : 9,
                maxed ? OptionalInt.empty() : OptionalInt.of(5), Optional.ofNullable(rarity), locked, maxed, page, 12);
    }

    private void read(int page, boolean searching, BoxShard... shards) {
        book.merge(new BoxReading.Reading(page, page == 0 ? 1 : 2, searching, List.of(shards), 0), page * 60000L);
    }

    private BoxBook.Totals totals(BoxBook source) {
        return source.totals(id -> OptionalDouble.of(2.5), rules);
    }

    @Test void pagesAndSearch() {
        read(1, false, bat);
        read(2, false, snake);
        assertEquals(12, totals(book).shards());
        assertEquals(30, totals(book).value());
        assertEquals(4, book.coverage(300000).minutes());
        assertTrue(book.coverage(300000).complete());
        read(0, true, shard("Snake", 0, 8, Rarity.EPIC, false, true));
        assertEquals(11, totals(book).shards());
        assertFalse(book.coverage(300000).complete());
        read(2, false);
        assertEquals(3, totals(book).shards());
        read(0, false, shard("Bee", 0, 8, Rarity.RARE, false, false));
        assertEquals(8, totals(book).shards());
        assertEquals(1, book.coverage(300000).pages());
    }

    @Test void searchResultIsNotThePageOfThatNumber() {
        read(1, false, bat);
        read(2, false, snake);
        read(1, true, shard("Snake", 1, 9, Rarity.EPIC, false, true));
        assertFalse(book.elsewhere(snake.id(), 1L));
        var labels = book.encode();
        assertEquals(12, totals(BoxBook.decode(id -> Optional.ofNullable(labels.get(id)))).shards());
        assertTrue(book.elsewhere(bat.id(), 1L), "bat was read on page 1, not in this search");
        read(1, false, bat);
        assertFalse(book.elsewhere(bat.id(), 1L));
        assertTrue(book.elsewhere(snake.id(), 1L), "snake is on page 2, wherever a search showed it");
        assertEquals(12, totals(book).shards());
    }

    @Test void sendsAndReadiness() {
        read(1, false, bat);
        assertTrue(book.sent(bat.id(), bat.name(), 1, 0).isEmpty());
        assertEquals(bat, book.sent(bat.id(), bat.name(), 1, 1).orElseThrow());
        assertTrue(book.sent(bat.id(), bat.name(), 1, 2).isEmpty());
        read(2, false, snake);
        assertEquals(3, totals(book).pending());
        assertEquals(1, totals(book).ready());
        assertEquals(10, totals(book).surplus());
        var excluded = book.totals(id -> OptionalDouble.empty(), new Rules(0, "", true, false, -1));
        assertEquals(0, excluded.ready());
        assertEquals(12, excluded.unpriced());
        read(1, false, bat);
        assertEquals(0, totals(book).pending());
        assertEquals(0, totals(book).ready());
    }

    @Test void aMissingHuntingLevelIsNotReady() {
        // Molthorn is a Legendary that needs Hunting 20, Birries is Common.
        read(1, false, shard("Molthorn", 1, 6, Rarity.LEGENDARY, false, false), shard("Birries", 1, 6, Rarity.COMMON, false, false));
        assertEquals(2, totals(book).ready(), "an unknown level hides nothing");
        var early = book.totals(id -> OptionalDouble.empty(), new Rules(0, "", true, true, 19));
        assertEquals(1, early.ready());
        var gated = early.rows().stream().filter(row -> row.shard().name().equals("Molthorn")).findFirst().orElseThrow();
        assertEquals(20, gated.hunting());
        assertTrue(BoxCard.hover(gated, false, true, null).toString().contains("Hunting 20"));
        assertEquals(2, book.totals(id -> OptionalDouble.empty(), new Rules(0, "", true, true, 20)).ready());
    }

    @Test void keepRules() {
        var known = shard("Bee", 2, 15, Rarity.COMMON, false, false);
        read(2, false, snake, known, shard("A", 2, 90, null, false, false),
                shard("B", 2, 40, Rarity.RARE, true, false));
        assertEquals(19, totals(book).surplus());
        assertEquals(48, totals(book).surplusValue());
        assertEquals(2, totals(book).ready());
        assertEquals(7, new Rules(3, "", true, true, -1).surplus(known, 15));
        assertEquals(0, new Rules(0, "Bat, bEe ", true, true, -1).surplus(known, 15));
        assertEquals(0, new Rules(0, "", false, true, -1).surplus(snake, 9));
    }

    /** Bogged was saved as SHARD_BOGGED before its product SHARD_SEA_ARCHER was known. */
    @Test void aShardSavedUnderItsFormerIdStays() {
        read(1, false, bat, new BoxShard("Bogged", "SHARD_BOGGED", 7, 9, OptionalInt.of(5), Optional.of(Rarity.COMMON),
                false, false, 1, 13));
        read(2, false, snake);
        var labels = book.encode();
        var copy = BoxBook.decode(key -> Optional.ofNullable(labels.get(key)));
        assertEquals(19, totals(copy).shards());
        assertTrue(copy.coverage(200000).complete());
        assertEquals(7, copy.amounts().get("SHARD_SEA_ARCHER"));
        assertFalse(copy.amounts().containsKey("SHARD_BOGGED"));
    }

    @Test void labelsRoundTripAndDamageIsIsolated() {
        read(1, false, bat);
        read(2, false, snake);
        book.sent(bat.id(), bat.name(), 5, 130000);
        var labels = book.encode();
        var copy = BoxBook.decode(key -> Optional.ofNullable(labels.get(key)));
        assertEquals(totals(book), totals(copy));
        assertEquals(book.coverage(200000), copy.coverage(200000));
        labels.put(bat.id(), "broken");
        var partial = BoxBook.decode(key -> Optional.ofNullable(labels.get(key)));
        assertEquals(9, totals(partial).shards());
        assertFalse(partial.coverage(200000).complete());
        labels.put("index", "broken");
        assertEquals(0, totals(BoxBook.decode(key -> Optional.ofNullable(labels.get(key)))).shards());
    }
}
