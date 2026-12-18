package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;
import java.time.Instant;
import static io.github.maltenn.skyblockultimate.features.items.ExperimentTask.*;
import static io.github.maltenn.skyblockultimate.features.items.SuperpairsTier.*;

class ExperimentBookTest {
    static class Counters implements ExperimentBook.Store {
        final Map<String, Long> counts = new HashMap<>();
        final Map<String, String> labels = new HashMap<>();
        public void add(String key, long amount) { counts.merge(key, amount, Long::sum); }
        public long total(String key) { return counts.getOrDefault(key, 0L); }
        public long session(String key) { return total(key); }
        public Optional<String> label(String key) { return Optional.ofNullable(labels.get(key)); }
        public void setLabel(String key, String value) { labels.put(key, value); }
    }

    @Test void totals() {
        var store = new Counters();
        var book = new ExperimentBook(store, () -> 0);
        book.startDay(Instant.EPOCH);
        for (var task : ExperimentTask.values()) {
            book.claim(new RewardScreen.Reading(task, HIGH, List.of()),
                    new RewardPricer.Quote(List.of(), 1000, 50, false), Instant.EPOCH);
        }
        assertEquals(1, store.total("attempts.high"));
        assertEquals(1, store.total("addons.chronomatron"));
        assertEquals(1, store.total("addons.ultrasequencer"));
        assertEquals(150, store.total("xp"));
        book.cost("serum_used", 100);
        assertEquals(List.of(150, 300, 500), List.of(1, 2, 3).stream().map(ExperimentBook::charge).toList());
        book.bits(950);
        assertEquals(2900, book.profit());
        assertEquals(2900, book.sessionPerAttempt());
        assertEquals(1000, new ExperimentBook(store, () -> 2).perAttempt());
        book.startDay(Instant.EPOCH.plusSeconds(86400));
        assertEquals(0, book.today());
    }
}
