package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.FusionPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class FusionPatternsTest {
    @Test void examplesAndBoundaries() {
        for (var pattern : ALL) for (String line : pattern.examples()) {
            assertTrue(pattern.compiled().matcher(line).matches());
        }
        for (String other : List.of("Hunting Box", "(1/3) Hunting Box", "Attribute Menu", "Fusion Box [1/3]")) {
            assertFalse(BOX.compiled().matcher(other).matches());
        }
        assertFalse(PICK.compiled().matcher("Confirm Fusion").matches());
        assertFalse(CONFIRM.compiled().matcher("Shard Fusion").matches());
        assertFalse(CONFIRM.compiled().matcher("Confirm").matches());
        for (String n : List.of("1", "2", "1,234")) assertTrue(REQUIRED.compiled().matcher("Required to fuse: " + n).matches());
        for (String name : List.of("Condor", "A-B's 2")) {
            var result = RESULT.compiled().matcher(name + " NEW SHARD");
            assertTrue(result.matches());
            assertEquals(name, result.group("name"));
            assertEquals("NEW SHARD", result.group("fresh"));
        }
        for (String line : List.of("", "Required to fuse: 5", "Click to fuse!", "A".repeat(61))) {
            assertFalse(RESULT.compiled().matcher(line).matches());
        }
        assertTrue(PURE.compiled().matcher("PURE REPTILE! doubled").matches());
        assertFalse(PURE.compiled().matcher("You said PURE REPTILE").matches());
        assertFalse(PURE.compiled().matcher("PURE REPTILES ARE COOL").matches());
    }
}
