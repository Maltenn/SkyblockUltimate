package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class RarePatternsTest {
    @Test
    void examplesAndWholeNames() {
        for (var pattern : RarePatterns.ALL)
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches());
        for (String name : List.of("Minos Inquisitor", "King Minos", "Sphinx", "Manticore")) {
            assertTrue(RarePatterns.MOB.compiled().matcher(name + " ").matches());
            for (String tier : List.of("", "Ancient ", "Ancient Royal ")) {
                var match = RarePatterns.MOB.compiled().matcher(tier + name);
                assertTrue(match.matches());
                assertEquals(name, match.group("kind"));
            }
        }
        for (String name : List.of("Minos Hunter", "Minos Inquisitor Hunter", "Zombie", "small Sphinx"))
            assertFalse(RarePatterns.MOB.compiled().matcher(name).matches());
    }

    @Test
    void onlyDiggerLines() {
        for (String name : List.of("Minos Inquisitor", "Minotaur", "Siamese Lynx")) {
            var match = RarePatterns.DUG.compiled().matcher("Watch your step! You dug out a " + name + "!");
            assertTrue(match.matches());
            assertEquals(name, match.group("name"));
        }
        for (String line : List.of("You dug out a Griffin Burrow! (1/4)", "You dug out a Griffin Feather!",
                "RARE DROP! You dug out a Mythos Fragment!", "RARE DROP! You dug out a Griffin Feather!",
                "Wow! You dug out 120,000 coins!",
                "Party > Player: Oh! You dug out a Manticore!", "You completed a burrow chain!"))
            assertFalse(RarePatterns.DUG.compiled().matcher(line).matches());
    }
}
