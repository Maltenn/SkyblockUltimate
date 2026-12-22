package io.github.maltenn.skyblockultimate.core.command;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class RadialLayoutTest {
    @Test void compassAndChipCentres() {
        int[][] expected = {{0,0,0,0,0,0,0,0}, {0,0,0,1,1,1,0,0},
                {0,0,1,1,1,2,2,0}, {0,1,1,2,2,3,4,4}, {0,1,2,3,4,5,6,7}};
        int[] counts = {1, 2, 3, 5, 8};
        for (int n = 0; n < counts.length; n++) {
            int count = counts[n];
            int[] row = expected[n];
            var layout = RadialLayout.of(count, 64, 16);
            for (int i = 0; i < 8; i++) {
                double angle = i * Math.PI / 4;
                assertEquals(row[i], layout.pick((float) Math.sin(angle) * 192, (float) -Math.cos(angle) * 192));
            }
            for (int i = 0; i < count; i++) {
                assertEquals(i, layout.pick(layout.centerX(i), layout.centerY(i)));
                assertEquals(64, Math.hypot(layout.centerX(i), layout.centerY(i)), .001);
                if (count == 1) continue;
                double boundary = (i + .5) * Math.TAU / count;
                int next = (i + 1) % count;
                assertEquals(Math.min(i, next), at(layout, boundary));
                assertEquals(i, at(layout, boundary - .0001));
                assertEquals(next, at(layout, boundary + .0001));
            }
        }
    }

    private static int at(RadialLayout layout, double angle) {
        return layout.pick((float) Math.sin(angle) * 64, (float) -Math.cos(angle) * 64);
    }

    @Test void cancelAndStep() {
        var layout = RadialLayout.of(8, 64, 16);
        assertEquals(-1, layout.pick(0, 0));
        assertEquals(-1, layout.pick(15.99f, 0));
        assertEquals(2, layout.pick(16.01f, 0));
        assertEquals(-1, layout.pick(Float.NaN, 30));
        assertEquals(-1, layout.pick(20, Float.NaN));
        assertEquals(-1, RadialLayout.of(0, 64, 16).pick(20, 30));
        assertEquals(-1, RadialLayout.step(-1, 0, 1));
        assertEquals(0, RadialLayout.step(-1, 5, 1));
        assertEquals(4, RadialLayout.step(-1, 5, -1));
        assertEquals(0, RadialLayout.step(4, 5, 1));
        assertEquals(4, RadialLayout.step(0, 5, -1));
    }
}
