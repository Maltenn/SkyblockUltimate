package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.AshfangPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class AshfangPatternsTest {
    @Test
    void catalogue() {
        var catalog = new PatternCatalog();
        catalog.observed("SkyHanni AshfangManager.kt onMobSpawn", FAMILY);
        catalog.observed("SkyHanni AshfangFreezeCooldown.kt ashfang.freeze.cryogenic", FREEZE);
        catalog.observed("SkyHanni PlayerDeathManager.kt chat.player.death-nocolor", OWN_DEATH);
        for (var pattern : List.of(FAMILY, FREEZE, OWN_DEATH)) {
            var compiled = catalog.compiled(pattern);
            for (var example : pattern.examples()) {
                var match = compiled.matcher(example);
                assertTrue(match.matches(), example);
                if (pattern == FAMILY) assertEquals(example.substring(7).strip(), match.group("kind"));
                assertFalse(compiled.matcher("Party > Alex: " + example).matches());
            }
            for (var bad : List.of("Ruins of Ashfang", "Ashfang Follower 10M❤", "Ashfangs", "AshfangFollower",
                    "Ashfang ", "Ashfang Acolyte's Cryogenic Blast hit you for 1 damage!",
                    "Ashfang Follower's Cryogenic Blast hit you for  damage!",
                    " ☠ ZeroHazel was killed by Ashfang.", " ☠ You were killed by Bladesoul."))
                assertFalse(compiled.matcher(bad).matches(), bad);
        }
        for (var down : List.of("ASHFANG DOWN!", "   ASHFANG DOWN!"))
            assertTrue(CrimsonPatterns.DOWN.compiled().matcher(down).matches());
    }
}
