package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockXpGained;
import java.util.List;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class LevelBarStateTest {
    private final LevelBarState state = new LevelBarState();

    @Test
    void onlyHundredPointFractionsAdvanceAndWrap() {
        state.onTab(302, 45);
        assertEquals("302:45", state.label());
        assertTrue(state.fresh());
        assertEquals("tab", state.source());
        state.onGain(new SkyblockXpGained(5, "", OptionalLong.empty(), OptionalLong.empty()));
        state.onGain(new SkyblockXpGained(5, "", OptionalLong.of(50), OptionalLong.of(200)));
        assertEquals("302:45", state.label());
        assertEquals("tab", state.source());
        state.onGain(new SkyblockXpGained(53, "", OptionalLong.of(98), OptionalLong.of(100)));
        assertEquals(2, state.toNext().orElseThrow());
        state.onGain(new SkyblockXpGained(5, "", OptionalLong.of(3), OptionalLong.of(100)));
        assertEquals("303:3", state.label());
        assertEquals("action_bar", state.source());
    }

    @Test
    void savedIsProvisional() {
        state.restore("302:45");
        assertEquals("saved", state.source());
        assertFalse(state.fresh());
        assertEquals("302:45", state.label());
        state.onTab(287, 24);
        assertTrue(state.fresh());
        assertEquals("287:24", state.label());
        state.restore(state.label());
        state.onLevel(260);
        assertEquals(260, state.level().orElseThrow());
        assertTrue(state.progress().isEmpty());
        assertTrue(state.fresh());
        state.restore("302:45");
        state.onMenu(287, 24);
        assertEquals("287:24", state.label());
        assertEquals("menu", state.source());
    }

    @Test
    void gainDoesNotLockInAnIncorrectSavedLevel() {
        state.restore("302:45");
        state.onGain(new SkyblockXpGained(5, "", OptionalLong.of(50), OptionalLong.of(100)));
        assertEquals("302:50", state.label());
        state.onTab(287, 50);
        assertEquals("287:50", state.label());
    }

    @Test
    void clearAndMalformedLabelsLeaveNoReading() {
        state.restore("302:45");
        state.clear();
        for (String bad : List.of("", "x:1", "302:140", "302", "-1:0", "302:45:1")) {
            state.restore(bad);
            assertEquals("", state.label());
            assertTrue(state.level().isEmpty());
            assertTrue(state.progress().isEmpty());
            assertTrue(state.toNext().isEmpty());
            assertTrue(state.nextUnlock().isEmpty());
            assertEquals("none", state.source());
            assertFalse(state.fresh());
        }
    }
}
