package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class AttributeBookTest {
    static AttributeEntry entry(String name, int level, int need, int max) {
        return new AttributeEntry(name, name, ShardIds.productId(name), Optional.of(ShardLevels.Rarity.RARE),
                1, Optional.of("Global"), level, need, max, Optional.of(false), level >= 0, 1);
    }

    static AttributeRead.Page page(int page, int pages, boolean filtered, AttributeEntry... entries) {
        return new AttributeRead.Page(page, pages, filtered, AttributeRead.Advanced.ON,
                Optional.empty(), Optional.empty(), Optional.empty(), List.of(entries), 0);
    }

    private final AttributeBook book = new AttributeBook();
    private final AttributeEntry a = entry("A", 2, 1, 27);
    private final AttributeEntry b = entry("B", 1, 2, 47);

    @Test void coverageAndReplacement() {
        book.merge(page(1, 2, false, a, b), 100);
        book.merge(page(2, 2, true, entry("A", 4, 3, 20)), 200);
        assertEquals(2, book.entries().size());
        assertEquals(4, book.named("a").orElseThrow().level());
        assertEquals(1, book.coverage(60100).read());
        assertEquals(1, book.coverage(60100).minutes());
        book.merge(page(2, 2, false, a), 300);
        assertTrue(book.coverage(300).complete());
        book.merge(page(1, 3, true, b), 400);
        assertEquals(0, book.coverage(400).read());
        assertTrue(book.coverage(400).filtered());
    }

    @Test void massSyphonNeedsFreshPages() {
        book.merge(page(1, 2, false, a), 0);
        book.merge(page(2, 2, false, b), 0);
        assertFalse(book.more(0));
        assertEquals(2, book.syphon("a", 3, 6, 1, 200).orElseThrow());
        var next = book.named("A").orElseThrow();
        assertEquals(6, next.level());
        assertEquals(1, next.need());
        assertEquals(27, next.toMax());
        assertTrue(book.more(3200));
        assertFalse(book.more(3201));
        book.merge(page(2, 2, false, b), 3300);
        assertTrue(book.coverage(3300).stale());
        book.merge(page(1, 2, false, next), 3400);
        assertFalse(book.coverage(3400).stale());
        assertEquals(3, book.entries().iterator().next().spent());
        book.boxRead(id -> true);
        assertEquals(3, book.entries().iterator().next().spent());
        book.boxRead(id -> false);
        assertEquals(0, book.entries().iterator().next().spent());
        assertTrue(book.syphon("Missing", 1, 1, 2, 3500).isEmpty());
        assertEquals(1, book.unmapped());
        assertTrue(book.coverage(3500).stale());
    }

    @Test void independentChecksums() {
        book.merge(page(1, 1, false, a, b), 12);
        book.syphon("A", 2, 3, 1, 15);
        book.toggle("B", true, 17);
        var labels = book.encode();
        assertEquals(labels, AttributeBook.decode(k -> Optional.ofNullable(labels.get(k))).encode());
        labels.put(a.id(), labels.get(a.id()) + "!");
        var restored = AttributeBook.decode(k -> Optional.ofNullable(labels.get(k)));
        assertTrue(restored.named("A").isEmpty());
        assertTrue(restored.named("B").orElseThrow().enabled().orElseThrow());
        assertTrue(restored.coverage(20).stale());
        assertTrue(AttributeBook.decode(k -> Optional.of("garbage")).entries().isEmpty());
    }

    @Test void aShardSavedUnderItsFormerIdStays() {
        var bogged = new AttributeEntry("Bogged", "Bogged", "SHARD_BOGGED", Optional.of(ShardLevels.Rarity.RARE),
                1, Optional.of("Global"), 4, 1, 27, Optional.of(false), true, 1);
        book.merge(page(1, 1, false, a, bogged), 12);
        var labels = book.encode();
        var restored = AttributeBook.decode(k -> Optional.ofNullable(labels.get(k)));
        assertEquals("SHARD_SEA_ARCHER", restored.named("Bogged").orElseThrow().id());
        assertFalse(restored.coverage(20).stale());
    }

    @Test void bounded() {
        book.merge(page(1, 1, false, IntStream.range(0, 410).mapToObj(i -> entry("N" + i, 1, 2, 47))
                .toArray(AttributeEntry[]::new)), 0);
        var labels = book.encode();
        assertEquals(400, AttributeBook.decode(k -> Optional.ofNullable(labels.get(k))).entries().size());
        assertFalse(book.coverage(0).complete());
    }

    private static final long HOUR = AttributeBook.SAVED_WITHIN;

    private static AttributeRead.Page totals(AttributeEntry... entries) {
        return new AttributeRead.Page(1, 1, false, AttributeRead.Advanced.ON, Optional.of(new AttributeRead.Total(2, 9)),
                Optional.empty(), Optional.empty(), List.of(entries), 0);
    }

    private static long savedAt(AttributeBook book, AttributeEntry entry) {
        var labels = book.encode();
        return AttributeBook.decode(k -> Optional.ofNullable(labels.get(k))).entries().stream()
                .filter(s -> s.entry().id().equals(entry.id())).findFirst().orElseThrow().time();
    }

    @Test void aShardSeenAgainIsSavedOnceAnHour() {
        book.merge(page(1, 1, false, a, b), 0);
        String saved = book.encode().get(a.id());
        for (long now = 60_000; now < HOUR; now += 60_000) {
            book.merge(page(1, 1, false, a, b), now);
            assertEquals(saved, book.encode().get(a.id()));
            assertEquals(now, book.levels(true).readAtMillis(), "this session knows the exact time");
            assertEquals(0, book.coverage(now).minutes());
        }
        book.merge(page(1, 1, false, a, b), HOUR);
        assertEquals(HOUR, savedAt(book, a), "never more than an hour behind, however often it was seen");
    }

    @Test void newsIsSavedAtOnce() {
        book.merge(page(1, 1, false, a, b), 0);
        var up = entry("A", 3, 1, 26);
        book.merge(page(1, 1, false, up, b), 1000);
        assertEquals(1000, savedAt(book, a));
        assertEquals(0, savedAt(book, b));
        assertEquals(3, book.levels(true).byShard().get(a.id()).level());
        book.syphon("B", 1, 2, 1, 2000);
        assertEquals(2, book.levels(true).byShard().get(b.id()).level());
        assertEquals(2000, savedAt(book, b));
        book.merge(page(1, 1, false, up, entry("B", 2, 1, 46)), 3000);
        assertEquals(3000, savedAt(book, b), "the menu confirms what chat said");
        book.merge(page(1, 1, false, up), 500);
        assertEquals(500, savedAt(book, a), "a clock set back");
    }

    @Test void aRestartTrustsTheSameTotals() {
        book.merge(totals(a, b), 0);
        assertTrue(book.preferLead(9));
        book.merge(page(1, 1, false, a, b), 1000);
        assertFalse(book.preferLead(9));
        var labels = book.encode();
        assertFalse(AttributeBook.decode(k -> Optional.ofNullable(labels.get(k))).preferLead(9));
        book.merge(totals(a, b), 2000);
        assertTrue(book.preferLead(9));
        var again = book.encode();
        assertTrue(AttributeBook.decode(k -> Optional.ofNullable(again.get(k))).preferLead(9));
        assertEquals(1000, savedAt(book, a));
    }

    @Test void aWarpKeepsTheTimeOfTheLastLook() {
        book.merge(page(1, 2, false, a), 0);
        book.merge(page(2, 2, false, b), 1000);
        book.merge(page(1, 2, false, a), HOUR - 2000);
        book.merge(page(2, 2, false, b), HOUR - 1000);
        assertEquals(HOUR - 2000, book.levels(true).readAtMillis());
        var labels = book.encode();
        var again = AttributeBook.decode(k -> Optional.ofNullable(labels.get(k)));
        assertEquals(HOUR - 2000, again.levels(true).readAtMillis(), "Diana's gear panel shows this age");
        assertEquals(labels, again.encode(), "and nothing is saved anew for it");
        again.merge(page(1, 2, false, a), HOUR);
        assertEquals(HOUR, savedAt(again, a), "an hour counts from what was saved");
    }
}
