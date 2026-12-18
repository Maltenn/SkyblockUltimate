package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class StackPatternsTest {
    @Test
    void examplesAndGroups() {
        for (var pattern : StackPatterns.ALL) {
            for (String line : pattern.examples()) assertTrue(pattern.compiled().matcher(line).matches(), line);
        }
        var bonus = StackPatterns.BONUS.compiled().matcher("Tiered Bonus: Hydra Strike (4/4)");
        assertTrue(bonus.matches());
        assertEquals("Hydra Strike", bonus.group("name"));
        assertEquals("4", bonus.group("worn"));
        var stack = StackPatterns.SYMBOL.compiled().matcher("Each Arcane Vision Ѫ stack grants you +2%");
        assertTrue(stack.matches());
        assertEquals("Ѫ", stack.group("symbol"));
        var max = StackPatterns.MAX.compiled().matcher("At 10 stacks, the spells also explode on hit.");
        assertTrue(max.matches());
        assertEquals("10", max.group("max"));
        var decay = StackPatterns.DECAY.compiled().matcher("Lose 2 stacks after 3.5s of not gaining a stack");
        assertTrue(decay.matches());
        assertEquals("3.5", decay.group("seconds"));
        assertEquals("2", decay.group("lost"));
    }

    @Test
    void statOnly() {
        var pattern = StackPatterns.FEROCITY.compiled();
        for (String line : List.of(" Ferocity: \uE00B1,204.5", "Ferocity: ⫽1,204.5", "Ferocity: 1,204.5 buff")) {
            var match = pattern.matcher(line);
            assertTrue(match.matches());
            assertEquals("1,204.5", match.group("value"));
        }
        assertFalse(pattern.matcher("Current Ferocity Bonus: 5").matches());
    }
}
