package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.DianaRatePatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class DianaRatePatternsTest {
    @Test
    void rawAndCleanStatsOnly() {
        for (var pattern : ALL) {
            for (String line : pattern.examples()) assertTrue(read(pattern, line).isPresent(), line);
            for (String line : List.of("- +1 Magic Find", "- +5 Tracking", "Magic Find IV",
                    "Gain +10 Magic Find.", "ℏ Gain +4 Magic Find while killing Slayer", "  Pet Growth 63.8",
                    "  Tracking 1,20", " Magic Find: 1,23.5"))
                assertTrue(read(pattern, line).isEmpty(), line);
        }
        assertEquals(1204.5, read(io.github.maltenn.skyblockultimate.api.skyblock.MagicFind.MENU, "  Magic Find 1,204.5").orElseThrow());
        assertEquals(17.5, read(MENU_TRACKING, " \uE077 Tracking 17.5").orElseThrow());
        assertEquals(68.9, read(io.github.maltenn.skyblockultimate.api.skyblock.MagicFind.TAB, " Magic Find: \uE01A68.9").orElseThrow());
        assertEquals(17.5, read(TAB_TRACKING, "Tracking: 17.5 Elusive").orElseThrow());
        assertTrue(read(MENU_TRACKING, "Tracking: 17.5 Elusive").isEmpty());
    }
}
