package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class TickPatternsTest {
    @Test
    void acceptsOnlyBossDialogue() {
        for (var pattern : List.of(TickPatterns.STORM_DEFEATED, TickPatterns.STORM_CHARGE, TickPatterns.NECRON_INTRO,
                TickPatterns.NECRON_DROP, TickPatterns.STORM_CRUSHED)) {
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches());
            for (String other : List.of("[BOSS] Storm: Pathetic Maxor, just like expected.",
                    "[BOSS] Storm: THAT WAS ONLY IN MY WAY!", "[BOSS] Necron: All this, for nothing...",
                    "Party > [MVP+] Bob: I should have known that I stood no chance.")) {
                assertFalse(pattern.compiled().matcher(other).matches());
            }
        }
    }
}
