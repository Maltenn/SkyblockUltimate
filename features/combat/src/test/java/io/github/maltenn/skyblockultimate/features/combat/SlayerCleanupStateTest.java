package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.combat.SlayerLevels.*;
import static io.github.maltenn.skyblockultimate.features.combat.SlayerCleanupTagsTest.*;
import org.junit.jupiter.api.Test;

class SlayerCleanupStateTest {
    private final SlayerCleanupState state = new SlayerCleanupState();

    @Test
    void demonGapAndLineSwitch() {
        state.location("crimson_isle");
        state.sight(boss(BLAZE, false), 0);
        assertNull(state.scope("fight", SPIDER, 0, 5, FEET, 16).line());
        state.sight(boss(BLAZE, true), 0);
        assertEquals(BLAZE, state.scope("quest", SPIDER, 4000, 5, FEET, 16).line());
        assertTrue(state.scope("fight", null, 5000, 5, FEET, 16).near());
        assertNull(state.scope("fight", null, 5001, 5, FEET, 16).line());
        assertEquals(SPIDER, state.scope("quest", SPIDER, 5001, 5, FEET, 16).line());
        state.sight(boss(SPIDER, true), 6000);
        assertEquals(SPIDER, state.scope("fight", null, 6000, 0, FEET, 16).line());
        state.location("combat_1");
        assertNull(state.scope("fight", SPIDER, 6000, 5, FEET, 16).line());
        assertEquals(SPIDER, state.scope("island", SPIDER, 6000, 5, FEET, 16).line());
    }

    @Test
    void wrongOrIgnored() {
        for (String place : new String[]{"hub", "garden", "dungeon", "kuudra"}) {
            state.location(place);
            state.sight(boss(BLAZE, true), 0);
            assertNull(state.scope("quest", BLAZE, 0, 5, FEET, 16).line());
        }
    }
}
