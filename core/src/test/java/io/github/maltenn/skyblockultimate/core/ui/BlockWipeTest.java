package io.github.maltenn.skyblockultimate.core.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BlockWipeTest {
    private final BlockWipe wipe = new BlockWipe();
    private final FixedWidthMeasurer measurer = new FixedWidthMeasurer();

    private RecordingPainter at(double now, boolean base) {
        var painter = new RecordingPainter();
        wipe.paint(painter, measurer, 640, 360, now, base);
        return painter;
    }

    private int full(double now) {
        int count = 0;
        for (int row = 0; row < BlockWipe.ROWS; row++) {
            for (int column = 0; column < BlockWipe.COLUMNS; column++) {
                count += wipe.scale(column, row, now) == 1 ? 1 : 0;
            }
        }
        return count;
    }

    @Test
    void itCoversWaitsAndClears() {
        assertTrue(at(0, true).calls.isEmpty());
        wipe.place(0x7BE88F, "Garden", 0);
        wipe.cover(0);
        assertEquals(0, full(0));
        assertTrue(full(300) > 0 && full(300) < 144);
        assertEquals(144, full(BlockWipe.MS));
        assertTrue(at(2000, true).calls.stream().anyMatch(c -> c.startsWith("text GARDEN")));
        wipe.clear(2000);
        assertEquals(144, full(2000));
        assertFalse(at(2000 + BlockWipe.MS - 1, false).calls.isEmpty());
        assertTrue(at(2000 + BlockWipe.MS, false).calls.isEmpty());
        assertFalse(wipe.active());
    }

    @Test
    void aShortLoadTurnsRoundWhereItIs() {
        wipe.cover(0);
        float before = wipe.scale(3, 2, 150);
        assertTrue(before > 0);
        wipe.clear(150);
        assertEquals(Math.min(1, before), wipe.scale(3, 2, 150), 1e-4f);
        for (double now = 150; now < 150 + BlockWipe.MS; now += 10) {
            assertEquals(0, wipe.scale(15, 8, now), "a block that had not come does not come any more");
        }
        at(150 + BlockWipe.MS, false);
        assertFalse(wipe.active());
    }

    @Test
    void aSecondChangeOfServerGoesOnFromTheFirst() {
        wipe.cover(0);
        at(1000, true);
        wipe.clear(1000);
        double now = 1250;
        float[] left = new float[16];
        for (int i = 0; i < 16; i++) {
            left[i] = Math.clamp(wipe.scale(i, 4, now), 0, 1);
        }
        wipe.cover(now);
        for (int i = 0; i < 16; i++) {
            assertEquals(left[i], wipe.scale(i, 4, now), 1e-4f);
        }
        assertEquals(144, full(now + BlockWipe.MS));
        wipe.cover(now + 900); // told again on every resize: nothing starts over
        assertEquals(144, full(now + 900));
    }

    @Test
    void onlyTheBlocksCoverTheRunningGame() {
        wipe.cover(0);
        assertTrue(at(0, true).calls.getFirst().startsWith("fill 0,0 640x360"));
        wipe.clear(60);
        assertTrue(at(60, false).calls.stream().noneMatch(c -> c.contains("640x360")));
    }
}
