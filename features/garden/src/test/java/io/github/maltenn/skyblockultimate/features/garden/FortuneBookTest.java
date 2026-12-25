package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.time.Duration;
import static io.github.maltenn.skyblockultimate.features.garden.FortuneReadTest.*;
import static io.github.maltenn.skyblockultimate.features.garden.FortuneSnapshot.*;

class FortuneBookTest {
    private final FortuneBook book = new FortuneBook();

    @Test void pairedReadExpiresOrDisappears() {
        book.read(SCREEN, "", 10);
        book.accept(FortuneRead.tab(List.of("Farming Fortune: 297", "Wheat Fortune: 123"), 20));
        assertEquals(new Total(420, Source.TAB, 29), book.trueFortune("Wheat", 49, "auto"));
        assertEquals(new Total(564.1, Source.MENU, 40), book.trueFortune("Wheat", 50, "auto"));
        assertEquals(Source.MENU, book.trueFortune("Wheat", 21, "menu").source());
        assertEquals(Source.MENU, book.trueFortune("Carrot", 21, "tab").source());
        assertEquals(297, book.universal(21));
        book.accept(FortuneRead.tab(List.of("Farming Fortune: 297"), 22));
        assertEquals(Source.MENU, book.trueFortune("Wheat", 22, "auto").source());
        book.read(menu("Unknown", item("Carrot Fortune 54.8", "Total Fortune: +55.01")), "", 23);
        assertEquals(561.61, book.trueFortune("Carrot", 23, "auto").value(), 0.001);
    }

    @Test void unknownRowsAndNegativeRemainder() {
        var total = new Total(12, Source.TAB, 0);
        assertEquals(List.of(new Row("Other", 12)), book.breakdown("Wheat", total, FortuneBook.Live.EMPTY).rows());
        var live = new FortuneBook.Live(FortuneRead.gear(List.of("Farming Fortune: +24")), null, "", 0, 0);
        var split = book.breakdown("Wheat", total, live);
        assertEquals(-12, split.other());
        assertTrue(split.rows().getLast().warning());
        assertEquals(12, split.rows().stream().mapToDouble(Row::amount).sum());
        assertEquals(3, book.plot());
        book.read(menu("Configure Plots", item("Plot", "+5 Farming Fortune")), "", 1);
        assertEquals(5, book.plot());
    }

    @Test void penaltyAndEffectiveOnlyOnMenu() {
        // Below 100% Bonus Pest Chance the loss begins with the fourth pest.
        assertEquals(List.of(0, 0, 5, 15, 30, 50, 75, 75), java.util.stream.LongStream.of(0, 3, 4, 5, 6, 7, 8, 10)
                .mapToObj(book::penaltyPercent).toList());
        // The recorded page for 118%: 0-4 Pests SAFE, 5 Pests -5%.
        book.read(SCREEN, "", 1);
        assertEquals(List.of(0, 5, 15, 30, 50), java.util.stream.LongStream.of(4, 5, 6, 7, 8)
                .mapToObj(book::penaltyPercent).toList());
        book.read(menu("Handbook", item("Garden Infestation", FortunePatterns.INFESTATION.examples().toArray(String[]::new))), "", 2);
        assertEquals(5, book.penaltyPercent(5));
        assertEquals(15, book.penaltyPercent(6));
        assertEquals(85, new Total(100, Source.MENU, 0).effective(15));
        assertEquals(100, new Total(100, Source.TAB, 0).effective(15));
    }

    @Test void theTabListKnowsBonusPestChance() {
        var saved = new Memory();
        book.accept(FortuneRead.tab(List.of(" Farming Fortune: \uE051297", " Bonus Pest Chance: \uE019118"), 1));
        assertEquals(0, book.penaltyPercent(4));
        assertEquals(5, book.penaltyPercent(5));
        // Without the line the last one still counts, also after a restart.
        book.accept(FortuneRead.tab(List.of("Farming Fortune: 297"), 2));
        book.clearTab();
        book.saveChance(saved);
        assertEquals(5, book.penaltyPercent(5));
        assertEquals(5, FortuneBook.restore(saved).penaltyPercent(5));
        assertEquals(15, FortuneBook.restore(new Memory()).penaltyPercent(5));
        // Other gear, no menu since.
        book.read(SCREEN, "", 3);
        book.accept(FortuneRead.tab(List.of("Bonus Pest Chance: 60"), 4));
        assertEquals(15, book.penaltyPercent(5));
    }

    @Test void perProfileTrackerRestoresAllSources() {
        var first = new Memory();
        book.read(SCREEN, "", 10);
        book.read(menu("Crop Upgrades", item("Wheat", "Current Tier: 5/9", "Wheat Fortune: +25")), "", 11);
        book.read(menu("Anita", item("Extra Farming Fortune", "You have: +12 Farming Fortune", "Jacob's Ticket x100")), "", 12);
        book.read(menu("Bestiary", item("The Garden", "Garden Bonus", "+57.6 Farming Fortune")), "", 13);
        book.read(new io.github.maltenn.skyblockultimate.api.skyblock.Menu("pets", "Pets", Optional.empty(), 54,
                List.of(item("[Lvl 100] Elephant", "Farming Fortune: +160"))), "Elephant", 14);
        book.save(first);
        assertNull(FortuneBook.restore(new Memory()).trueFortune("Wheat", 20, "auto"));
        var restored = FortuneBook.restore(first);
        var total = restored.trueFortune("Wheat", 20, "auto");
        assertEquals(new Total(564.1, Source.MENU, 10), total);
        assertEquals(100, restored.anita().tickets());
        var live = new FortuneBook.Live(FortuneRead.gear(List.of("Wheat Fortune: +4")), null, "Elephant", 2, 10);
        var result = restored.breakdown("Wheat", total, live);
        assertEquals(10, result.rows().size());
        assertEquals(564.1, result.rows().stream().mapToDouble(Row::amount).sum(), 1e-9);
        assertEquals(202.6, result.other(), 1e-9);
        assertFalse(restored.breakdown("Wheat", total, FortuneBook.Live.EMPTY).rows().contains(new Row("Pet", 160)));
    }

    private static final class Memory implements Tracker {
        final Map<String, Double> totals = new HashMap<>();
        final Map<String, String> labels = new HashMap<>();
        public Optional<String> label(String key) { return Optional.ofNullable(labels.get(key)); }
        public void setLabel(String key, String value) { labels.put(key, value); }
        public void removeLabel(String key) { labels.remove(key); }
        public void replace(String key, double value) { totals.put(key, value); }
        public double total(String key) { return totals.getOrDefault(key, 0d); }
        public void add(String key, double amount) { throw new UnsupportedOperationException(); }
        public double session(String key) { throw new UnsupportedOperationException(); }
        public Set<String> sessionCounters() { throw new UnsupportedOperationException(); }
        public double perHour(String key) { throw new UnsupportedOperationException(); }
        public Duration activeTime() { throw new UnsupportedOperationException(); }
        public void resetSession() { throw new UnsupportedOperationException(); }
        public io.github.maltenn.skyblockultimate.api.event.Subscription onReset(Runnable listener) { throw new UnsupportedOperationException(); }
    }
}
