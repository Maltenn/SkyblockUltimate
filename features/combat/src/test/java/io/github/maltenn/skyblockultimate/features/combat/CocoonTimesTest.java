package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class CocoonTimesTest {
    @Test
    void rollingMedian() {
        var times = new CocoonTimes();
        times.record(.5);
        times.record(40);
        times.record(7);
        times.record(3);
        assertEquals(6.4, times.estimate());
        times.record(5);
        assertEquals(5, times.estimate());
        times.record(8);
        assertEquals(6, times.estimate());
        for (int i = 0; i < 11; i++) times.record(1);
        assertEquals(2, times.estimate());
        for (int i = 0; i < 11; i++) times.record(30);
        assertEquals(15, times.estimate());
        times.clear();
        assertEquals(6.4, times.estimate());
    }
}
