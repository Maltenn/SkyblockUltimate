package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class MuncherPatternsTest {
    private static final String NPC = "[NPC] Fossil Muncher: ";
    private static final String ASK = NPC + "the fossil i want ";

    @Test
    void catalogueExamples() {
        var catalog = new PatternCatalog();
        catalog.observed("Skyblocker FossilMuncher.java and FossilMuncherTest.java", MuncherPatterns.RIDDLE);
        catalog.unverified(MuncherPatterns.ATE, MuncherPatterns.REWARD, MuncherPatterns.FULL);
        for (var pattern : MuncherPatterns.ALL) {
            assertTrue(catalog.contains(pattern.key()));
            for (String example : pattern.examples()) assertTrue(catalog.compiled(pattern).matcher(example).matches());
        }
    }

    @Test
    void clues() {
        for (var f : MuncherBook.ALL) {
            var match = MuncherPatterns.RIDDLE.compiled().matcher(ASK + f.riddle() + "!");
            assertTrue(match.matches());
            assertEquals(f.riddle(), match.group("riddle"));
        }
        for (String clue : List.of("is a hint", "had a long, pointy-tail", "live'd  underwater")) {
            var match = MuncherPatterns.RIDDLE.compiled().matcher(ASK + clue);
            assertTrue(match.matches());
            assertEquals(clue, match.group("riddle"));
        }
    }

    @Test
    void unrelatedLines() {
        for (String line : List.of(NPC + "mmm nope not hungry for that fossil.", NPC + "that is not a fossil",
                NPC + "take powder", NPC + "u feed me more fossil tomorrow?", NPC + "me so cold. me so hungry.",
                "[NPC] Fetchur: its useful during celebrations", "Player: " + ASK + "lived underwater",
                "You received +500 Glacite Powder!")) {
            for (var pattern : MuncherPatterns.ALL) assertFalse(pattern.compiled().matcher(line).matches(), line);
        }
    }
}
