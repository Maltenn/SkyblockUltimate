package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class PinBoardTest {
    private final PinBoard board = new PinBoard();
    private final SackBook book = new SackBook();

    private SackBook.Entry entry(String key, String name, String id) {
        return new SackBook.Entry(key, name, Optional.ofNullable(id), "mining", 100, OptionalLong.empty(),
                false, SackBook.Certainty.EXACT, 0);
    }

    private void resolve(String text, int limit, long now) {
        board.resolve(PinList.parse(text).pins(), book, Map.of("A", 500.0), true, limit, 10, 4, now);
    }

    @Test
    void resolutionAndAmbiguity() {
        resolve("coal", 1, 0);
        assertEquals(PinBoard.State.UNRESOLVED, board.rows(0).getFirst().state());
        book.restore("mining", new SackBook.Sack("Mining", 0), List.of(
                entry("A", "Coal", "FUEL"), entry("B", "Blue Ore", null), entry("C", "Red Ore", null)));
        resolve("fuel,B,cOal,red,ore", 6, 0);
        assertEquals(List.of("A", "B", "A", "C", "?"), board.rows(0).stream()
                .map(r -> r.entry().map(SackBook.Entry::key).orElse("?")).toList());
    }

    @Test
    void timeAndRecentRows() {
        book.restore("mining", new SackBook.Sack("Mining", 0), List.of(
                entry("A", "Coal", "A"), entry("B", "Blue Ore", "B"), entry("C", "Red Ore", "C")));
        board.changed(Map.of("A", 5L, "B", 1L), 0);
        board.changed(Map.of("A", 2L), 59000);
        resolve("Coal:200", 2, 59000);
        assertTrue(board.rows(59000).getFirst().perHour().isEmpty());
        board.changed(Map.of("A", 3L), 60000);
        board.changed(Map.of("C", -4L), 61000);
        resolve("Coal:200", 2, 61000);
        var rows = board.rows(61000);
        assertEquals(2, rows.size());
        assertTrue(rows.getLast().filled());
        assertEquals("C", rows.getLast().entry().orElseThrow().key());
        var coal = rows.getFirst();
        assertEquals(500, coal.value());
        assertEquals(600, coal.perHour().orElseThrow());
        assertEquals(600, coal.secondsToGoal().orElseThrow());
        assertEquals(3, coal.flashDelta());
        assertFalse(board.due(63999));
        assertTrue(board.due(64000));
        assertEquals(0, board.rows(64000).getFirst().flashDelta());
        assertTrue(board.rows(600001).getFirst().perHour().isEmpty());
        assertFalse(board.due(700000));
    }
}
