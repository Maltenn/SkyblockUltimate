package io.github.maltenn.skyblockultimate.api.text;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class TextMemoTest {
    private final List<String> read = new ArrayList<>();
    private final TextMemo<Integer> memo = new TextMemo<>(line -> {
        read.add(line);
        return line.isEmpty() ? null : line.length();
    });

    @Test
    void aLineIsReadOnceWhileItKeepsShowing() {
        for (int i = 0; i < 5; i++) {
            memo.begin("pattern");
            assertEquals(6, memo.get("Zombie"));
            assertEquals(6, memo.get("Zombie"));
            assertNull(memo.get(""));
        }
        assertEquals(List.of("Zombie", ""), read);
    }

    @Test
    void aLineThatWasGoneForAWholeReadIsForgotten() {
        memo.begin();
        memo.get("Zombie");
        memo.begin();
        memo.begin();
        memo.get("Zombie");
        assertEquals(List.of("Zombie", "Zombie"), read);
    }

    @Test
    void aNewBasisReadsEverythingAgain() {
        memo.begin("old");
        memo.get("Zombie");
        memo.begin("new");
        memo.get("Zombie");
        assertEquals(List.of("Zombie", "Zombie"), read);
    }
}
