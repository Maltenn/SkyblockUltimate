package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

import static io.github.maltenn.skyblockultimate.features.dungeons.PuzzleEntry.State.*;

class PuzzleBoardTest {
    @Test
    void readsRowsAnywhere() {
        var rows = PuzzleBoard.read(PuzzlePatterns.STATUS.examples());
        assertEquals(List.of(OPEN, SOLVED, OPEN, FAILED, SOLVED), rows.stream().map(PuzzleEntry::state).toList());
        assertEquals("Teleport Maze", rows.get(2).name());
        assertEquals("Alex", rows.get(1).who());
        assertEquals("Player_1", rows.getLast().who());
        assertEquals("", rows.getFirst().who());
        assertEquals(3, PuzzleBoard.declared(List.of("Crypts: 5", "Puzzles: (3)")).orElseThrow());
    }

    @Test
    void mirroredAndRepeatedRows() {
        var rows = PuzzleBoard.read(List.of("Blaze: [✦]", "[MVP+] Player1: [✔]", "Puzzles: (2)",
                "Blaze: [✦]", "Blaze: [✔] (Sam)", "???: [✦]", "???: [✦]", "Bob's 2: [~]"));
        assertEquals(List.of("blaze", "blaze#2", "???", "???#2", "bob's2"),
                rows.stream().map(PuzzleEntry::key).toList());
        assertEquals(UNKNOWN, rows.getLast().state());
    }

    @Test
    void malformed() {
        var lines = Arrays.asList(null, "", "Puzzles: (99999999999999)", "[][]::", "Crypts: 3");
        assertTrue(PuzzleBoard.read(lines).isEmpty());
        assertTrue(PuzzleBoard.declared(lines).isEmpty());
    }
}
