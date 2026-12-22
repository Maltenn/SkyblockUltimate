package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.skyblock.Sidebar;
import java.time.Instant;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class ContestPaceStateTest {
    private final Instant start = Instant.parse("2026-12-21T12:15:00Z");
    private final ContestPaceState state = new ContestPaceState();

    private void read(int second, String... lines) {
        var section = new java.util.ArrayList<String>();
        section.add("Jacob's Contest");
        section.addAll(List.of(lines));
        state.sidebar(new Sidebar("", section, List.of(List.of("Other", "GOLD with 5"), section), List.of()),
                start.plusSeconds(second));
    }

    private ContestPaceState.Live live(int second) {
        return state.live(start.plusSeconds(second), "", "", 0).orElseThrow();
    }

    @Test void slidingWindowPauseAndNewContest() {
        assertFalse(state.active(start.minusSeconds(1)));
        assertTrue(state.active(start));
        read(0, "  Wheat 18m17s", "Collected 100");
        assertEquals(1097, live(0).seconds());
        assertNull(live(0).word());
        read(9, "○ Wheat 18m", "Collected 190");
        assertEquals(0, live(9).pace());
        read(60, "○ Wheat 17m", "Collected 700");
        assertEquals(600, live(60).pace());
        assertEquals(10900, live(60).projected());
        read(80, "○ Wheat 16m40s", "Collected 700");
        assertTrue(live(80).paused());
        assertEquals(600, live(80).pace());
        assertEquals(700, live(80).projected());
        read(90, "○ Wheat 16m30s", "Collected 750");
        assertFalse(live(90).paused());
        assertEquals(100, live(90).pace());
        assertFalse(state.active(start.plusSeconds(1200)));
        assertTrue(state.live(start.plusSeconds(1200), "", "", 0).isEmpty());
        assertTrue(state.active(start.plusSeconds(3600)));
        assertTrue(state.live(start.plusSeconds(3600), "", "", 0).isEmpty());
    }

    @Test void tabAndFarmFallback() {
        state.active(start);
        read(0, "Starts In: 8m", "○ Mushroom", "Other", "GOLD with 5");
        assertTrue(state.live(start, "", "", 0).isEmpty());
        read(0, "Spooky Festival 15m", "Collected 123");
        assertTrue(state.live(start, "", "", 0).isEmpty());
        state.sidebar(Sidebar.EMPTY, start);
        state.tab(List.of("○ Wheat ◆ Top 1.5%", "○ Mushroom"));
        assertEquals(1.5, live(15).top());
        assertEquals(1185, live(15).seconds());
        assertEquals(0, state.live(start, "Carrot", "", 6000).orElseThrow().pace());
        state.tab(List.of());
        var farm = state.live(start, "Melon", "Wheat, Melon Slice", 6000).orElseThrow();
        assertEquals("Melon", farm.crop());
        assertEquals(100, farm.pace());
    }
}
