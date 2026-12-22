package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class BactePatternsTest {
    @Test
    void exactNamesAndSingleSteps() {
        for (var p : BactePatterns.ALL)
            for (var s : p.examples()) assertTrue(p.compiled().matcher(s).matches());
        for (String s : new String[]{"Bacteria", "Magma Bacteria", "Bat", "Bac is growing into Bacte!",
                "Bat is growing into Bact!", "[MVP+] Alex: ⚠ Get back in the arena or you will DIE! ⚠"})
            for (var p : BactePatterns.ALL) assertFalse(p.compiled().matcher(s).matches());
        for (int i = 1; i < 5; i++) assertTrue(BactePatterns.GROW.compiled().matcher(
                "Bacte".substring(0, i) + " is growing into " + "Bacte".substring(0, i + 1) + "!").matches());
        var match = BactePatterns.ZONE.compiled().matcher(BactePatterns.ZONE.examples().getLast());
        assertTrue(match.matches());
        assertEquals(12, match.group("marks").length());
    }
}
