package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class TimePatternsTest {
    @Test
    void catchOnly() {
        var pattern = TimePatterns.CAUGHT.compiled();
        for (String line : TimePatterns.CAUGHT.examples()) assertTrue(pattern.matcher(line).matches());
        // UNVERIFIED, no reference for rare names in a catch.
        for (String name : List.of("King Minos", "a Exalted Minos Inquisitor", "an Ancient Sphinx")) {
            var match = pattern.matcher("CAUGHT! You cocooned " + name + "!");
            assertTrue(match.matches());
            assertTrue(RareKind.match(match.group("name"), java.util.Set.of()).isPresent());
        }
        for (String line : List.of("You cocooned a Zombie!", "[SBO] Cocooned a Sphinx!",
                "Party > Alex: CAUGHT! You cocooned a Sphinx!")) assertFalse(pattern.matcher(line).matches());
    }
}
