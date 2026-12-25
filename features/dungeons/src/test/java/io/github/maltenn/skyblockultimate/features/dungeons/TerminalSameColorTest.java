package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.TerminalSameColor.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.ui.Comfort;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class TerminalSameColorTest extends ColorReplay {
    private static final String TITLE = "Change all to same color!";

    private void contents(String first, String second, String third) {
        game.accept(new Facts.MenuContents(1, List.of(item(10, first + "_stained_glass_pane", false),
                item(11, second + "_stained_glass_pane", false), item(12, third + "_stained_glass_pane", false),
                item(13, "lime_stained_glass_pane", false))));
    }

    private Optional<SlotDecoration> forward(String count) {
        return Optional.of(new SlotDecoration(Optional.of(count), 0xffffff, OptionalInt.of(0x283adf86)));
    }

    @Test
    void replansAndRenewsCachedMarks() {
        open(TITLE);
        inactive();
        contents("blue", "red", "orange");
        assertEquals(forward("1"), overlay(10));
        assertEquals(DARK, overlay(11));
        assertEquals(Optional.of(SlotDecoration.text("1R", 0xffb86b)), overlay(12));
        assertTrue(overlay(13).isEmpty());
        assertEquals("red", values.get(TARGET).orElseThrow());
        assertEquals(2L, values.get(CLICKS).orElseThrow());
        assertEquals(2L, values.get(LEFT).orElseThrow());
        assertEquals(3L, values.get(TOTAL).orElseThrow());
        settings.set(SHOW_BUTTON, false);
        assertEquals(Optional.of(SlotDecoration.text("1", 0xffb86b)), overlay(12));
        var safe = values.publish(Comfort.SAFE_COLORS);
        safe.set(true);
        assertEquals("1", overlay(10).orElseThrow().text().orElseThrow());
        assertEquals("✔", overlay(11).orElseThrow().text().orElseThrow());
        assertEquals("1R", overlay(12).orElseThrow().text().orElseThrow());
        safe.set(false);
        settings.set(DIM_DONE, false);
        assertTrue(overlay(11).isEmpty());
        settings.set(BOTH_WAYS, false);
        assertEquals("orange", values.get(TARGET).orElseThrow());
        assertEquals(3L, values.get(CLICKS).orElseThrow());
        assertEquals(forward("2"), overlay(10));
        assertEquals(forward("1"), overlay(11));
        assertTrue(overlay(12).isEmpty());
        contents("red", "orange", "orange");
        assertEquals(1L, values.get(LEFT).orElseThrow());
        assertEquals(1L, values.get(CLICKS).orElseThrow());
        assertEquals(forward("1"), overlay(10));
        assertTrue(resets.isEmpty());
        assertEquals(1, opened.size());
        disable("terminal_same_color");
        inactive();
        assertTrue(overlay(10).isEmpty());
    }

    @Test
    void detectsLossOfAllPreviousTargetPanesBeforeReplanning() {
        open(TITLE);
        contents("red", "red", "orange");
        close();
        inactive();
        assertTrue(cleared.isEmpty());
        assertTrue(resets.isEmpty());
        now = now.plusSeconds(1);
        open(TITLE);
        now = now.plusSeconds(1);
        contents("green", "green", "yellow");
        contents("orange", "blue", "blue");
        assertEquals("blue", values.get(TARGET).orElseThrow());
        assertEquals(2L, values.get(CLICKS).orElseThrow());
        assertEquals(1L, values.get(LEFT).orElseThrow());
        now = now.plusMillis(500);
        contents("blue", "blue", "blue");
        settings.set(SHOW_BUTTON, false);
        assertEquals(0L, values.get(LEFT).orElseThrow());
        assertEquals(List.of(
                Map.of("terminal", "same_color", "clicks", 1L, "total", 3L, "colour", "red"),
                Map.of("terminal", "same_color", "clicks", 1L, "total", 3L, "colour", "green")), opened);
        assertEquals(List.of(Map.of("terminal", "same_color", "done_before", 2L)), resets);
        assertEquals(List.of(Map.of("terminal", "same_color", "total", 3L, "seconds", 1.5)), cleared);
    }

    @Test
    void floorGate() {
        open(TITLE);
        contents("blue", "red", "orange");
        assertEquals(forward("1"), overlay(10));
        floor("F3");
        inactive();
        assertTrue(overlay(10).isEmpty());
        settings.set(FLOOR7_ONLY, false);
        assertEquals(forward("1"), overlay(10));
        settings.set(FLOOR7_ONLY, true);
        inactive();
        floor("M7");
        assertEquals(forward("1"), overlay(10));
        floor("F7");
        assertEquals(forward("1"), overlay(10));
        assertEquals(1, opened.size());
    }
}
