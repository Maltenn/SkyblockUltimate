package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class PuzzlePatternsTest {
    @Test
    void catalogue() {
        for (var pattern : PuzzlePatterns.ALL) {
            for (String line : pattern.examples()) assertTrue(pattern.compiled().matcher(line).matches(), line);
        }
        var row = PuzzlePatterns.STATUS.compiled().matcher("Higher Or Lower: [✔] (Player_1)");
        assertTrue(row.matches());
        assertEquals("Higher Or Lower", row.group("name"));
        assertEquals("✔", row.group("glyph"));
        assertEquals("Player_1", row.group("player"));
        var failure = PuzzlePatterns.LOST.compiled().matcher("PUZZLE FAIL! Webhead1104 lost Tic Tac Toe! Yikes!");
        assertTrue(failure.matches());
        assertEquals("Webhead1104", failure.group("player"));
        assertEquals("lost Tic Tac Toe! Yikes!", failure.group("what"));
        for (var pattern : List.of(PuzzlePatterns.TTT, PuzzlePatterns.QUIZ_LOST)) {
            var chat = pattern.compiled().matcher(pattern.examples().getFirst());
            assertTrue(chat.matches());
            assertEquals("Player1", chat.group("player"));
        }
    }

    @Test
    void rejectsUnrelatedLines() {
        for (String line : List.of("Puzzles: [✔]", "Secrets Found: 0%", "Crypts: 3",
                "[MVP+] Player1: [✔]", "Water: [[]", "Water: [✔✔]", "Water: [✔] (Alex) says hi",
                "[STATUE] Oruo the Omniscient: Answer incorrectly, and your moment of ineptitude will live on for generations.")) {
            for (var pattern : PuzzlePatterns.ALL) assertFalse(pattern.compiled().matcher(line).matches(), line);
        }
    }
}
