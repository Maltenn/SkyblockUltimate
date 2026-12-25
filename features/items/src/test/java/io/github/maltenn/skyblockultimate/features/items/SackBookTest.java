package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.SackBook.Certainty.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class SackBookTest {
    private final SackBook book = new SackBook();

    private SackReading.Line line(String name, long amount) {
        return new SackReading.Line(name, name, Optional.of(name), amount, OptionalLong.of(100), false);
    }

    private SackReading.Reading page(SackReading.Line... lines) {
        return new SackReading.Reading("Mining Sack", "mining_sack", List.of(lines));
    }

    private SackMessage change(String name, long delta, long more) {
        return change(name, delta, more, 0);
    }

    private SackMessage change(String name, long delta, long more, long seconds) {
        var row = new SackMessage.Row(name, name, delta, "Large Mining Sack, Other Sack", 0);
        return new SackMessage(Math.max(delta, 0), Math.max(-delta, 0), List.of(row), more, 0, 0, 0, 0, 0, seconds);
    }

    @Test
    void certaintyAndCrossings() {
        book.apply(page(line("COAL", 95)), 10);
        assertEquals(EXACT, book.find("COAL").orElseThrow().certainty());
        assertTrue(book.apply(change("COAL", 5, 0), 11).crossed().contains("COAL"));
        assertTrue(book.apply(change("COAL", 1, 0), 12).crossed().isEmpty());
        assertEquals(TRACKED, book.findName("Coal").orElseThrow().certainty());
        book.apply(change("IRON", 3, 0), 13);
        var iron = book.find("IRON").orElseThrow();
        assertEquals(LOWER_BOUND, iron.certainty());
        assertEquals("mining_sack", iron.slug());
        book.apply(change("IRON", -5, 0), 14);
        iron = book.find("IRON").orElseThrow();
        assertEquals(0, iron.amount());
        assertEquals(DOUBT, iron.certainty());
        book.apply(change("COAL", -5, 2), 15);
        assertEquals(2, book.unaccounted);
        assertTrue(book.inDoubt(book.find("COAL").orElseThrow()));
        book.apply(new SackMessage(3, 1, List.of(), 0, 0, 0, 0, 0, 0, 0), 16);
        assertEquals(6, book.unaccounted);
        book.apply(new SackReading.Reading("Other Sack", "other_sack", List.of(line("WOOD", 7))), 17);
        assertFalse(book.inDoubt(book.find("WOOD").orElseThrow()));
        assertTrue(book.inDoubt(book.find("COAL").orElseThrow()));
        book.apply(page(line("COAL", 3)), 18);
        assertFalse(book.inDoubt(book.find("COAL").orElseThrow()));
        assertEquals(2, book.ageMillis("mining_sack", 20));
    }

    @Test
    void aSummaryIsNotAddedToAReadingThatAlreadyHoldsIt() {
        // Known before: the count of the window's start plus the summary, however much the menu showed.
        book.apply(page(line("COAL", 100)), 1_000);
        book.apply(page(line("COAL", 107)), 60_000);
        book.apply(change("COAL", 10, 0, 30), 70_000);
        var coal = book.find("COAL").orElseThrow();
        assertEquals(110, coal.amount());
        assertEquals(TRACKED, coal.certainty());
        // Taken out in the open menu, reported a moment later.
        book.apply(page(line("COAL", 46)), 80_000);
        var changes = book.apply(change("COAL", -64, 0, 30), 85_000);
        assertEquals(46, book.find("COAL").orElseThrow().amount());
        assertEquals(110, changes.before().get("COAL"));
        // The next summary starts after the last one.
        book.apply(change("COAL", 5, 0, 30), 90_000);
        assertEquals(51, book.find("COAL").orElseThrow().amount());
        // A reading older than the summary's seconds holds none of it.
        book.apply(page(line("COAL", 51)), 100_000);
        book.apply(page(line("COAL", 60)), 100_001);
        book.apply(change("COAL", 5, 0, 30), 130_002 + SackBook.LATE_MILLIS);
        assertEquals(65, book.find("COAL").orElseThrow().amount());
    }

    @Test
    void aSummaryThatArrivesLateIsNotTakenOffTwice() {
        // Live recording 2026-12-17: Acacia Log 5,552, one stack taken out with the sack open (the menu says
        // 5,488), and "[Sacks] -64 items. (Last 5s.)" 118 ticks after that page.
        book.apply(page(line("LOG_2", 5_552)), 1_000);
        book.apply(page(line("LOG_2", 5_488)), 2_350);
        book.apply(change("LOG_2", -64, 0, 5), 2_350 + 118 * 50);
        var logs = book.find("LOG_2").orElseThrow();
        assertEquals(5_488, logs.amount());
        assertEquals(TRACKED, logs.certainty());
    }

    @Test
    void theFirstReadingOfASackMayHoldPartOfTheSummary() {
        book.apply(page(line("COAL", 50), line("IRON", 50), line("GOLD", 50)), 60_000);
        book.apply(change("COAL", 10, 0, 30), 70_000);
        assertEquals(50, book.find("COAL").orElseThrow().amount());
        assertEquals(LOWER_BOUND, book.find("COAL").orElseThrow().certainty());
        // Opened again, then emptied by hand: the readings explain the whole summary.
        book.apply(page(line("COAL", 55), line("IRON", 50), line("GOLD", 50)), 100_000);
        book.apply(page(line("COAL", 5), line("IRON", 50), line("GOLD", 50)), 101_000);
        book.apply(change("COAL", -50, 0, 30), 105_000);
        assertEquals(5, book.find("COAL").orElseThrow().amount());
        assertEquals(TRACKED, book.find("COAL").orElseThrow().certainty());
        // Unknown before and not explained: the reading stays, in doubt.
        book.apply(new SackReading.Reading("Other Sack", "other_sack", List.of(line("WOOD", 20))), 110_000);
        book.apply(change("WOOD", -5, 0, 30), 112_000);
        assertEquals(20, book.find("WOOD").orElseThrow().amount());
        assertEquals(DOUBT, book.find("WOOD").orElseThrow().certainty());
    }

    @Test
    void pageSequenceAndAggregates() {
        book.apply(page(line("COAL", 10), line("IRON", 92), line("GOLD", 3)), 1);
        book.apply(new SackReading.Reading("Mining Sack", "mining_sack", List.of(line("COAL", 100)), 1, 2), 2);
        assertEquals(92, book.find("IRON").orElseThrow().amount());
        book.apply(new SackReading.Reading("Mining Sack", "mining_sack", List.of(line("IRON", 95)), 2, 2), 3);
        assertEquals(0, book.find("GOLD").orElseThrow().amount());
        Map<String, Double> prices = Map.of("IRON", 190.0);
        var totals = book.totals(prices, 90);
        assertEquals(new SackBook.Totals(195, 2, 190, 1, 1, 1, 0.65), totals);
        assertEquals(totals, book.sacks(prices, 90, 4).getFirst().totals());
        assertEquals("IRON", book.entries("", "value", prices).getFirst().key());
        assertEquals("COAL", book.entries("-gold", "amount", prices).getFirst().key());
        assertEquals(1, book.entries("full", "fill", prices).size());
        book.apply(page(line("IRON", 1)), 5);
        assertEquals(0, book.find("COAL").orElseThrow().amount());
    }
}
