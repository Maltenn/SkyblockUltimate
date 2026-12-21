package io.github.maltenn.skyblockultimate.platform.ui.vanilla;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TabListFitTest {
    private static final int PAD = 8;

    private static float sheet(float columnsWidth, int columns, int screen) {
        return columnsWidth + TabListFit.columnGap(columnsWidth, columns, screen, PAD) * (columns - 1) + 2 * PAD;
    }

    @Test
    void aWideListUsesTheRoomTheScreenHas() {
        // The Park, 2026-12-21: a full lobby passed 480 while the screen had room for far more.
        assertTrue(sheet(470, 4, 640) > 480);
        assertTrue(sheet(470, 4, 640) <= TabListFit.room(640));
        assertEquals(TabListFit.GAP, TabListFit.columnGap(470, 4, 640, PAD));
    }

    @Test
    void columnsMoveCloserBeforeTheSheetGivesUp() {
        assertEquals(TabListFit.GAP_NARROW, TabListFit.columnGap(410, 4, 480, PAD));
        assertTrue(sheet(410, 4, 480) <= TabListFit.room(480));
    }

    @Test
    void theUsualGapStaysWhenItJustFits() {
        assertEquals(TabListFit.GAP, TabListFit.columnGap(400, 4, 480, PAD));
        assertEquals(TabListFit.GAP_NARROW, TabListFit.columnGap(400.5f, 4, 480, PAD));
    }
}
