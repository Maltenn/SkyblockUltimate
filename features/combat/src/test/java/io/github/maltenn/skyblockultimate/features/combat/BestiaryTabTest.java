package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import java.util.List;

class BestiaryTabTest {
    @Test
    void shapesAndDuplicates() {
        for (String example : BestiaryPatterns.TAB.examples()) {
            var line = BestiaryTab.read(List.of(example, example)).getFirst();
            assertEquals("ghost", line.key());
            assertEquals(example.endsWith("MAX"), line.complete());
        }
        var list = BestiaryTab.read(List.of("x", "Ghost: 5/10", "Ghost IC: MAX", "Cave Spider IV: 1k/2M",
                "Cave Spider IV: 1k/2M", "Ghost 5: 99999999999999999999/5"));
        assertEquals(1, list.size());
        assertEquals(4, list.getFirst().tier());
        assertEquals(2000000, list.getFirst().next().orElseThrow());
        assertFalse(list.getFirst().exact());
    }
}
