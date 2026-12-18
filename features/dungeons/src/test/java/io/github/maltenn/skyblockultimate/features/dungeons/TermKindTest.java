package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.*;

class TermKindTest {
    static final List<String> TITLES = List.of("Click in order!", "Correct all the panes!",
            "What starts with: 'A'?", "Select all the RED items!", "Change all to same color!",
            "Click the button on time!");

    private Optional<TermKind> kind(String title) {
        String type = title.equals(TITLES.get(2)) ? "terminal_starts_with" : Menu.UNKNOWN;
        return TermKind.of(new Menu(type, title, Optional.empty(), 36, List.of()));
    }

    @Test
    void titles() {
        for (var expected : TermKind.values()) {
            assertEquals(expected, kind(TITLES.get(expected.ordinal())).orElseThrow());
        }
        assertTrue(kind("Chest").isEmpty());
        assertTrue(kind("What starts with").isEmpty());
    }
}
