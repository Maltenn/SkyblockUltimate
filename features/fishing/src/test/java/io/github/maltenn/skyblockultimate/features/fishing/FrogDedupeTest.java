package io.github.maltenn.skyblockultimate.features.fishing;

import static io.github.maltenn.skyblockultimate.features.fishing.TrophyTier.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class FrogDedupeTest {
    private final FrogDedupe d = new FrogDedupe();

    @Test
    void catchFirst() {
        assertTrue(d.catchLine("bullfrog", GOLD, 0));
        assertFalse(d.discovery("bullfrog", GOLD, 3000));
        assertTrue(d.discovery("bullfrog", SILVER, 3000));
        assertTrue(d.discovery("bullfrog", GOLD, 3001));
    }

    @Test
    void discoveryFirst() {
        assertTrue(d.discovery("bullfrog", GOLD, 0));
        assertTrue(d.discovery("bullfrog", SILVER, 0));
        assertFalse(d.catchLine("bullfrog", GOLD, 3000));
        assertTrue(d.catchLine("bullfrog", GOLD, 3000));
        assertTrue(d.catchLine("bullfrog", SILVER, 3001));
    }
}
