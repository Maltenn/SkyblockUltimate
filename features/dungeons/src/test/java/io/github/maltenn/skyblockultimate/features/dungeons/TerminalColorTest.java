package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.TerminalColor.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.Comfort;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class TerminalColorTest extends ColorReplay {
    private static final String TITLE = "Select all the LIGHT BLUE items!";
    private static final Optional<SlotDecoration> GREEN = Optional.of(SlotDecoration.highlight(0x403adf86));

    private void contents(int done) {
        game.accept(new Facts.MenuContents(1, List.of(item(10, "light_blue_carpet", done >= 1),
                item(11, "light_blue_candle", done >= 2), item(12, "blue_wool", false), item(13, "stone", false))));
    }

    @Test
    void snapshotsAndCachedMarks() {
        open(TITLE);
        inactive();
        contents(0);
        assertEquals(GREEN, overlay(10));
        assertEquals(DARK, overlay(12));
        assertTrue(overlay(13).isEmpty());
        var safe = values.publish(Comfort.SAFE_COLORS);
        safe.set(true);
        assertEquals("▶", overlay(10).orElseThrow().text().orElseThrow());
        assertEquals("✖", overlay(12).orElseThrow().text().orElseThrow());
        safe.set(false);
        assertEquals("light_blue", values.get(TARGET).orElseThrow());
        assertEquals(2L, values.get(LEFT).orElseThrow());
        assertEquals(2L, values.get(TOTAL).orElseThrow());
        assertEquals(1L, values.get(UNKNOWN).orElseThrow());
        contents(1);
        assertEquals(1L, values.get(LEFT).orElseThrow());
        assertEquals(2L, values.get(TOTAL).orElseThrow());
        assertTrue(overlay(10).isEmpty());
        assertEquals(GREEN, overlay(11));
        assertEquals(DARK, overlay(12));
        settings.set(DIM_OTHERS, false);
        assertTrue(overlay(12).isEmpty());
        disable("terminal_color");
        inactive();
        assertTrue(overlay(11).isEmpty());
    }

    @Test
    void tracksProgressOnlyWithinOneOpen() {
        open(TITLE);
        contents(1);
        close();
        inactive();
        assertTrue(cleared.isEmpty());
        assertTrue(resets.isEmpty());
        now = now.plusSeconds(1);
        open(TITLE);
        now = now.plusSeconds(1);
        contents(0);
        contents(1);
        contents(0);
        now = now.plusMillis(250);
        contents(2);
        settings.set(DIM_OTHERS, false);
        assertEquals(List.of(
                Map.of("terminal", "color", "left", 1L, "total", 2L, "colour", "light_blue"),
                Map.of("terminal", "color", "left", 2L, "total", 2L, "colour", "light_blue")), opened);
        assertEquals(List.of(Map.of("terminal", "color", "done_before", 1L)), resets);
        assertEquals(List.of(Map.of("terminal", "color", "total", 2L, "seconds", 1.25)), cleared);
    }

    @Test
    void reopeningAfterEachClickIsOneVisit() {
        open(TITLE);
        contents(0);
        for (int done : List.of(1, 0, 2)) {
            now = now.plusSeconds(1);
            close();
            open(TITLE);
            contents(done);
        }
        assertEquals(1, opened.size());
        assertEquals(1, resets.size());
        assertEquals(3.0, cleared.getFirst().get("seconds"));
    }

    @Test
    void floorGate() {
        open(TITLE);
        contents(0);
        assertEquals(GREEN, overlay(10));
        floor("F3");
        inactive();
        assertTrue(overlay(10).isEmpty());
        settings.set(FLOOR7_ONLY, false);
        assertEquals(GREEN, overlay(10));
        settings.set(FLOOR7_ONLY, true);
        inactive();
        floor("F7");
        assertEquals(GREEN, overlay(10));
        floor("M7");
        assertEquals(GREEN, overlay(10));
        assertEquals(1, opened.size());
    }

    @Test
    void leavesOtherTerminalsAlone() {
        for (String title : List.of("Click in order!", "Correct all the panes!", "What starts with: 'S'?")) {
            open(title);
            game.accept(new Facts.MenuContents(1, List.of(item(10, "blue_stained_glass_pane", false))));
            inactive();
            assertTrue(overlay(10).isEmpty());
        }
        assertTrue(opened.isEmpty());
        assertTrue(cleared.isEmpty());
        assertTrue(resets.isEmpty());
    }
}
