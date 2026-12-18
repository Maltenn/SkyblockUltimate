package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class PuzzleNamingTest {
    @Test
    void aliasesAndFailures() {
        for (String name : List.of("Tic-Tac-Toe", "TIC tac TOE", "TicTacToe")) {
            assertEquals("tictactoe", PuzzleNaming.key(name));
            assertEquals("Tic Tac Toe", PuzzleNaming.failure("lost " + name + "!"));
        }
        assertEquals(PuzzleNaming.key("Higher Or Lower"), PuzzleNaming.key("Blaze"));
        assertEquals("Blaze", PuzzleNaming.failure("killed a Blaze in the wrong order! Yikes!"));
        assertEquals("Three Weirdos", PuzzleNaming.failure("was fooled by Evan!"));
        assertEquals("Quiz", PuzzleNaming.failure("lost Trivia"));
        assertEquals("", PuzzleNaming.failure("did something odd"));
    }
}
