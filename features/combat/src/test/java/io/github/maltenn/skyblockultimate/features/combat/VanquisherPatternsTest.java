package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class VanquisherPatternsTest {
    @Test
    void wholeLinesOnly() {
        for (var pattern : VanquisherPatterns.ALL) {
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches());
        }
        var chat = VanquisherPatterns.SPAWNING.compiled().asMatchPredicate();
        String line = "A Vanquisher is spawning nearby!";
        assertTrue(chat.test("   A Vanquisher  is spawning nearby!  "));
        assertFalse(chat.test("[MVP+] Alex: " + line));
        assertFalse(chat.test("Party > Alex: " + line));
        assertFalse(chat.test("You killed a Vanquisher!"));
        assertFalse(chat.test("BEWARE - Bladesoul Is Spawning."));
        var name = VanquisherPatterns.MOB.compiled().asMatchPredicate();
        assertTrue(name.test("Vanquisher"));
        assertFalse(name.test("Vanquisher Spirit"));
        assertFalse(name.test("Wither Skeleton"));
    }
}
