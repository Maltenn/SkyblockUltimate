package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

import static io.github.maltenn.skyblockultimate.features.dungeons.PuzzleEntry.State.*;

class PuzzleLedgerTest {
    private final PuzzleLedger ledger = new PuzzleLedger();

    @Test
    void boundedCardKeepsPartialReadHintAndOverflow() {
        var rows = PuzzleBoard.read(java.util.stream.IntStream.rangeClosed(1, 9)
                .mapToObj(i -> "Room " + i + ": [✦]").toList());
        String card = new PuzzleCard.View(rows, 10, 9, true, false, 0).render().toString();
        assertTrue(card.contains("9 open"));
        assertTrue(card.contains("Room 6"));
        assertFalse(card.contains("Room 7"));
        assertTrue(card.contains("9 of 10 puzzles read"));
        assertTrue(card.contains("+3 more"));
    }

    @Test
    void firstTabOrderWinsOverChatOrder() {
        ledger.chat("Quiz", FAILED, "Alex", 2);
        board(3, "Blaze: [✖]", "Quiz: [✖]");
        board(4, "Quiz: [✖]", "Blaze: [✖]");
        assertEquals(List.of("Blaze", "Quiz"), order());
    }

    private List<PuzzleEntry> board(long seconds, String... lines) {
        return ledger.board(PuzzleBoard.read(List.of(lines)), PuzzleBoard.declared(List.of(lines)), seconds);
    }

    @Test
    void stableHistoryAndPartialReads() {
        board(1, "Puzzles: (3)", "Water Board: [✦]", "Quiz: [✦]", "Blaze: [✦]");
        var solved = board(4, "Quiz: [✦]", "Water Board: [✔] (Alex)").getFirst();
        assertEquals("Alex", solved.who());
        assertEquals(1, solved.firstSeen());
        assertEquals(4, solved.changedAt());
        assertTrue(ledger.stale("blaze"));
        assertEquals(2, ledger.read());
        assertEquals(3, ledger.declared());
        assertTrue(board(5, "Water Board: [✦]", "Blaze: [✦]").isEmpty());
        assertEquals(solved, ledger.entries().getFirst());
        assertEquals(List.of("Quiz", "Blaze", "Water Board"), order());
        assertEquals(1, ledger.chat("Quiz", FAILED, "Bob", 6).size());
        assertEquals(List.of("Blaze", "Quiz", "Water Board"), order());
        ledger.reset();
        assertTrue(ledger.entries().isEmpty());
        assertEquals(0, ledger.declared());
    }

    private List<String> order() {
        return new PuzzleCard.View(ledger.entries(), ledger.declared(), ledger.read(), true, false, 6)
                .rows().stream().map(PuzzleEntry::name).toList();
    }

    @Test
    void chatAndCorrections() {
        board(1, "Tic-Tac-Toe: [✦]");
        assertEquals(FAILED, ledger.chat("Tic Tac Toe", FAILED, "Bob", 2).getFirst().state());
        assertTrue(board(3, "Tic-Tac-Toe: [✖]").isEmpty());
        assertEquals("Bob", ledger.entries().getFirst().who());
        board(5, "Tic-Tac-Toe: [✔]");
        assertEquals(SOLVED, ledger.entries().getFirst().state());
        assertEquals("Bob", ledger.entries().getFirst().who());
        assertTrue(board(6, "Tic-Tac-Toe: [✔] (Alex)").isEmpty());
        assertEquals("Alex", ledger.entries().getFirst().who());
        assertEquals(1, ledger.entries().size());
        assertTrue(ledger.takeCleared());
        assertFalse(ledger.takeCleared());
    }

    @Test
    void aDraftOpensAFailedRoomAgain() {
        board(1, "Quiz: [✦]", "Blaze: [✦]");
        assertEquals(1, ledger.chat("Quiz", FAILED, "Bob", 2).size());
        assertTrue(board(3, "Quiz: [✦]", "Blaze: [✦]").isEmpty());
        assertEquals(FAILED, ledger.entries().getFirst().state(), "the tab is only behind");
        board(4, "Quiz: [✖] (Bob)", "Blaze: [✦]");
        board(5, "Quiz: [✦]", "Blaze: [✦]");
        assertEquals(OPEN, ledger.entries().getFirst().state());
        assertEquals("", ledger.entries().getFirst().who());
        assertEquals(1, board(6, "Quiz: [✖] (Ann)", "Blaze: [✦]").size(), "a second failure is news");
    }

    @Test
    void chatOnlyAndReveal() {
        board(1, "Puzzles: (2)", "???: [✦]");
        ledger.chat("Blaze", SOLVED, "Alex", 2);
        assertTrue(ledger.fromChat("blaze"));
        board(3, "Higher Or Lower: [✔]");
        assertFalse(ledger.fromChat("blaze"));
        assertEquals(1, ledger.entries().size());
        assertFalse(ledger.takeCleared());
        ledger.chat("Quiz", FAILED, "Bob", 4);
        board(5);
        assertEquals(2, ledger.entries().size());
        assertTrue(ledger.fromChat("quiz"));
    }
}
