package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import java.util.*;
import org.junit.jupiter.api.Test;

class StreakBookTest {
    private final Map<String, Long> totals = new HashMap<>();
    private final Map<String, Long> session = new HashMap<>();
    private final Map<String, String> labels = new HashMap<>();
    private final CreatureCatalog catalog = new CreatureCatalog(Set.of());
    private final StreakBook book = new StreakBook(new StreakBook.Store() {
        public long total(String key) { return totals.getOrDefault(key, 0L); }
        public long session(String key) { return session.getOrDefault(key, 0L); }
        public void add(String key, long amount) {
            totals.merge(key, amount, Long::sum);
            session.merge(key, amount, Long::sum);
        }
        public void replace(String key, long amount) {
            totals.put(key, amount);
            session.remove(key);
        }
        public Optional<String> label(String key) { return Optional.ofNullable(labels.get(key)); }
        public void setLabel(String key, String value) { labels.put(key, value); }
    }, catalog);
    private long now = SkyblockCalendar.EPOCH_SECOND * 1000;

    private StreakBook.Dug dig(String name) {
        return book.dug(catalog.resolve(name), Optional.empty(), now += 1000);
    }

    @Test
    void aDamagedDigTimeReadsAsUnknown() {
        labels.put("last.minos_inquisitor", "yesterday");
        assertEquals(-1, book.seconds("last.minos_inquisitor", now));
    }

    @Test
    void scopeAndOldSpelling() {
        totals.put("creature.siamese_lynx", 1L);
        dig("Siamese Lynx");
        session.clear();
        var next = dig("Siamese Lynxes");
        assertEquals(1, next.session());
        assertEquals(2, next.term());
        assertEquals(3, next.profile());
        now += SkyblockCalendar.YEAR_SECONDS * 1000;
        var later = dig("Siamese Lynxes");
        assertEquals(2, later.session());
        assertEquals(1, later.term());
        assertEquals(4, later.profile());
        assertEquals(2L, totals.get("t0.all"));
        assertEquals(1L, totals.get("t1.all"));
        assertEquals(3L, totals.get("all"));
    }

    @Test
    void eligibleDigsOnly() {
        dig("Minos Hunter");
        for (var rare : catalog.rares()) assertEquals(1L, totals.get("since." + rare.key()));
        book.dug(catalog.resolve("Gaia Construct"), Optional.of("RARE"), now);
        assertEquals(1L, totals.get("since.sphinx"));
        assertEquals(1L, totals.get("since.minos_inquisitor"));
        assertEquals(1L, totals.get("since.king_minos"));
        assertEquals(1L, totals.get("since.manticore"));
        book.dug(catalog.resolve("Gaia Construct"), Optional.of("LEGENDARY"), now);
        assertEquals(2L, totals.get("since.sphinx"));
        assertEquals(1L, totals.get("since.manticore"));
        book.dug(catalog.resolve("Gaia Construct"), Optional.of("MYTHIC"), now);
        assertEquals(3L, totals.get("since.sphinx"));
        assertEquals(2L, totals.get("since.manticore"));
    }

    @Test
    void anIneligibleDigDoesNotBreakBackToBack() {
        assertFalse(dig("Sphinx").backToBack());
        book.dug(catalog.resolve("Minos Hunter"), Optional.of("EPIC"), now);
        assertTrue(dig("Sphinx").backToBack());
        assertEquals(2L, totals.get("since.king_minos"));
        // With gating disabled the feature passes an empty rarity for every pet.
        book.dug(catalog.resolve("Minos Hunter"), Optional.empty(), now);
        assertFalse(dig("Sphinx").backToBack());
    }

    @Test
    void partialThenCompleteIntervals() {
        dig("Minos Hunter");
        long start = now;
        var first = dig("Sphinx");
        assertTrue(first.partial());
        assertEquals(Long.toString(start), labels.get("start.sphinx"));
        assertEquals(-1, first.seconds());
        assertEquals(1, first.since());
        assertFalse(totals.containsKey("best.sphinx"));
        assertEquals(0L, totals.get("since.sphinx"));
        assertEquals(2L, totals.get("since.manticore"));
        dig("Manticore");
        dig("King Minos");
        var second = dig("Sphinx");
        assertFalse(second.partial());
        assertEquals(3, second.seconds());
        assertEquals(1.5, second.average());
        assertEquals(2L, totals.get("best.sphinx"));
        var third = dig("Sphinx");
        assertTrue(third.backToBack());
        assertEquals(1, third.average());
        assertEquals(1L, totals.get("b2b.sphinx"));
        assertEquals(0L, totals.get("best.sphinx"));
        assertEquals(2L, totals.get("worst.sphinx"));
    }
}
