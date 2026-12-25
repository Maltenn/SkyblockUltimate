package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class PracticeMelodyTest {
    @Test
    void threeRowsOnTheBeat() {
        var melody = new PracticeMelody(new Random(9), 10);
        for (int expected : List.of(2, 3, 4, 5, 4, 3, 2, 1, 2)) {
            for (int i = 1; i < 10; i++) assertFalse(melody.tick());
            assertTrue(melody.tick());
            assertEquals(expected, melody.column());
        }
        for (int row = 1; row <= 3; row++) {
            assertFalse(melody.solved());
            if (melody.column() == melody.target()) for (int i = 0; i < 10; i++) melody.tick();
            assertFalse(melody.click(melody.button()));
            assertEquals(row, melody.row());
            for (int i = 0; i < 80 && melody.column() != melody.target(); i++) melody.tick();
            assertTrue(melody.click(row * 9 + 7));
        }
        assertTrue(melody.solved());
    }
}
