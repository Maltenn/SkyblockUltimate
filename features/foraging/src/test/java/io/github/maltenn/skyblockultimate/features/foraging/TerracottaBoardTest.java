package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class TerracottaBoardTest {
    @Test void allWallTargetsSolve() {
        int[] read = new int[32];
        int[] targets = {3, 2, 1, 0};
        for (int i = 0; i < 16; i++) {
            read[i] = i % 4;
            read[i + 16] = targets[i % 4];
        }
        var board = new TerracottaBoard(read, false);
        assertTrue(board.complete());
        assertTrue(board.solved());
        assertEquals(0, board.left());
        assertEquals(0, board.clicks());
        read[1] = -1;
        assertFalse(new TerracottaBoard(read, false).solved());
    }

    @Test void shortestTurnsToWest() {
        int[] read = new int[32];
        Arrays.fill(read, 16, 32, 3);
        read[16] = 0;
        read[17] = 1;
        read[18] = 2;
        var normal = new TerracottaBoard(read, false);
        var reversed = new TerracottaBoard(read, true);
        int[] expected = {-1, 2, 1, 0};
        int[] swapped = {1, 2, -1, 0};
        for (int i = 0; i < 4; i++) {
            assertEquals(expected[i], normal.turns(i));
            assertEquals(swapped[i], reversed.turns(i));
        }
        assertTrue(normal.complete());
        assertFalse(normal.solved());
        assertEquals(3, normal.left());
        assertEquals(4, normal.clicks());
    }

    @Test void holesNeverShiftOtherPairs() {
        int[] read = new int[32];
        for (int i = 0; i < 16; i++) read[i] = i % 3;
        int[] turns = {-1, 2, 1};
        for (int hole : new int[]{4, 20}) {
            int[] partial = read.clone();
            partial[hole] = -1;
            var board = new TerracottaBoard(partial, false);
            assertFalse(board.complete());
            assertFalse(board.solved());
            assertEquals(15, board.left());
            for (int i = 0; i < 16; i++) assertEquals(i == 4 ? 0 : turns[i % 3], board.turns(i));
        }
    }
}
