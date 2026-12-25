package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.AccessoryBag.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.time.Duration;

class AccessoryBookTest {
    private static final class Labels implements Tracker {
        final Map<String, String> data = new HashMap<>();
        public Optional<String> label(String key) { return Optional.ofNullable(data.get(key)); }
        public void setLabel(String key, String value) { data.put(key, value); }
        public void removeLabel(String key) { data.remove(key); }
        public void add(String key, double n) { throw new AssertionError(); }
        public void replace(String key, double n) { throw new AssertionError(); }
        public double session(String key) { throw new AssertionError(); }
        public Set<String> sessionCounters() { throw new AssertionError(); }
        public double total(String key) { throw new AssertionError(); }
        public double perHour(String key) { throw new AssertionError(); }
        public Duration activeTime() { throw new AssertionError(); }
        public void resetSession() { throw new AssertionError(); }
        public io.github.maltenn.skyblockultimate.api.event.Subscription onReset(Runnable listener) { throw new AssertionError(); }
    }

    @Test void replaceRestoreAndInvalidate() {
        var book = new AccessoryBook();
        var slots = Optional.of(new Slots(2, 4));
        var one = new Page(List.of(), List.of(AccessoryAdviceTest.dye(10, "A")), slots, 1, 2, "Rarity");
        var two = new Page(List.of(AccessoryAdviceTest.owned(10, "B", Rarity.RARE)), List.of(), slots, 2, 2, "Rarity");
        book.put(one, 1);
        assertFalse(book.complete());
        book.put(two, 2);
        assertTrue(book.complete());
        var tracker = new Labels();
        book.save(tracker);
        assertEquals(book.pages, AccessoryBook.restore(tracker).pages);
        assertEquals(2, AccessoryBook.restore(tracker).readAt);
        assertTrue(AccessoryBook.restore(new Labels()).pages.isEmpty());
        assertEquals(List.of(2000L), KeptItems.of(AccessoryBook.restore(tracker)).items().stream()
                .map(KeptItems.Item::seenMillis).toList(), "each page has its own age");
        tracker.removeLabel("page_times");
        assertEquals(-1, KeptItems.of(AccessoryBook.restore(tracker)).items().getFirst().seenMillis(),
                "saved by an earlier version: unknown, not fresh");
        tracker.setLabel("page.1", "bad");
        assertEquals(Map.of(2, two), AccessoryBook.restore(tracker).pages);
        book.put(new Page(List.of(), List.of(), slots, 2, 2, "Rarity"), 3);
        assertTrue(book.pages.get(2).owned().isEmpty());
        book.put(new Page(List.of(), List.of(), slots, 1, 2, "Game Stage"), 4);
        assertEquals(Set.of(1), book.pages.keySet());
        book.put(new Page(List.of(), List.of(), slots, 2, 3, "Game Stage"), 5);
        assertEquals(Set.of(2), book.pages.keySet());
    }
}
