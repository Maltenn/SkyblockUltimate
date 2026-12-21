package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class CapsulePatternsTest {
    @Test void examplesAndTolerances() {
        for (var pattern : CapsulePatterns.ALL) {
            for (String line : pattern.examples()) {
                assertTrue(pattern.compiled().matcher(line).matches());
                pattern.anchor().ifPresent(a -> assertTrue(line.contains(a)));
                if (pattern != CapsulePatterns.TAG) {
                    assertTrue(pattern.compiled().matcher("\uE123 " + line).matches());
                    assertFalse(pattern.compiled().matcher("prefix " + line).matches());
                }
            }
        }
        for (String line : List.of("You threw a Critter Capsule at the Blue Bug",
                "The Blue Bug escaped your Critter Capsule",
                "CAPTURE! You caught a Blue Bug and gained 2x Another Shard!")) {
            var pattern = line.startsWith("You") ? CapsulePatterns.THROWN
                    : line.startsWith("The") ? CapsulePatterns.ESCAPED : CapsulePatterns.CAUGHT;
            var match = pattern.compiled().matcher(line);
            assertTrue(match.matches());
            assertEquals("Blue Bug", match.group("critter"));
            assertEquals(1, CapsulePatterns.ALL.stream().filter(p -> p.compiled().matcher(line).matches()).count());
        }
        for (String kind : List.of("Strongarm", "Areita", "Solsnatcher")) {
            var match = CapsulePatterns.CAUGHT.compiled().matcher(CapsulePatterns.CAUGHT.examples().stream()
                    .filter(s -> s.contains(kind)).findFirst().orElseThrow());
            assertTrue(match.matches());
            assertEquals(kind, match.group("critter"));
        }
        var tag = CapsulePatterns.TAG.compiled().matcher("\uF888 SPARKLING Blue Bug");
        assertTrue(tag.matches());
        assertEquals("SPARKLING Blue Bug", tag.group("name"));
    }

    @Test void unrelated() {
        for (String line : List.of(
                "CAPTURE! You found Hideyho, and as a reward he gave you a Hideyho Shard!",
                "CAPTURE! You found Hideyho, and as a reward he gave you 4x Hideyho Shard!",
                "CAPTURE! You found the Hideyho, and as a reward it gave you 4x Hideyho Shard!",
                "LOOT SHARE! You received a Strongarm Shard!", "LASSO! You caught a Hideonleaf Shard!",
                "FLOOR DROP! You found a Strongarm Shard!", "[Lv5] Cinderbat 10/10❤", "Strongarm")) {
            for (var pattern : CapsulePatterns.ALL) assertFalse(pattern.compiled().matcher(line).matches());
        }
    }
}
