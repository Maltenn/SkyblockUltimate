package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.items.ColorDistance.Lab;
import org.junit.jupiter.api.Test;

class ColorDistanceTest {
    /** Reference pairs that Sharma, Wu and Dalal published for CIEDE2000 in 2005; they cover each turn of the hue. */
    @Test
    void agreesWithThePublishedPairs() {
        double[][] pairs = {
                {50, 2.6772, -79.7751, 50, 0, -82.7485, 2.0425}, {50, -1, 2, 50, 0, 0, 2.3669},
                {50, 2.4900, -0.0010, 50, -2.4900, 0.0009, 7.1792}, {50, 2.4900, -0.0010, 50, -2.4900, 0.0011, 7.2195},
                {50, 2.5, 0, 73, 25, -18, 27.1492}, {60.2574, -34.0099, 36.2677, 60.4626, -34.1751, 39.4387, 1.2644},
                {22.7233, 20.0904, -46.6940, 23.0331, 14.9730, -42.5619, 2.0373},
                {2.0776, 0.0795, -1.1350, 0.9033, -0.0636, -0.5514, 0.9082}};
        for (double[] pair : pairs) {
            var one = new Lab(pair[0], pair[1], pair[2]);
            var two = new Lab(pair[3], pair[4], pair[5]);
            assertEquals(pair[6], ColorDistance.between(one, two), 0.0001);
            assertEquals(pair[6], ColorDistance.between(two, one), 0.0001);
        }
    }

    @Test
    void labAndEnds() {
        var white = Lab.of(0xFFFFFF);
        assertEquals(100, white.l(), 0.001);
        assertEquals(0, Math.hypot(white.a(), white.b()), 0.01);
        assertEquals(53.24, Lab.of(0xFF0000).l(), 0.01);
        assertEquals(80.09, Lab.of(0xFF0000).a(), 0.02);
        assertEquals(100, ColorDistance.between(0, 0xFFFFFF), 0.01);
        assertEquals(0, ColorDistance.between(0x123456, 0x123456));
        assertTrue(ColorDistance.between(0x123456, 0x123457) < ColorDistance.SAME);
    }
}
