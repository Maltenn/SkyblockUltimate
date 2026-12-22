package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class PracticeCommandTest {
    @Test
    void grammar() {
        assertEquals("", PracticeCommand.run("").terminal());
        for (var word : List.of("order", "panes", "starts_with", "color", "same_color", "melody", "random", "section")) {
            assertEquals(word, PracticeCommand.run(word).terminal());
            assertNull(PracticeCommand.run(word).ping());
            for (int ping : List.of(0, 120, 500)) assertEquals(ping, PracticeCommand.run(word + " " + ping).ping());
        }
        for (var input : List.of("other", "100", "order -1", "section 501", "panes x", "random 3 5")) {
            assertFalse(PracticeCommand.run(input).error().isEmpty());
        }
    }
}
