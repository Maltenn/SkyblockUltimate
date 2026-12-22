package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class PracticePingTest {
    @Test
    void immediateRoundedAndCancelled() {
        var calls = new ArrayList<Integer>();
        new PracticePing(0, 0, new Random(1)).submit(() -> calls.add(1));
        var ping = new PracticePing(120, 0, new Random(1));
        ping.submit(() -> calls.add(2));
        ping.tick();
        ping.tick();
        assertEquals(List.of(1), calls);
        ping.tick();
        ping.submit(() -> calls.add(3));
        ping.clear();
        for (int i = 0; i < 5; i++) ping.tick();
        assertEquals(List.of(1, 2), calls);
    }

    @Test
    void jitterAndOrdering() {
        var ping = new PracticePing(150, 100, new Random(36));
        var calls = new ArrayList<Integer>();
        var ticks = new HashSet<Integer>();
        for (int i = 0; i < 100; i++) {
            int n = i;
            ping.submit(() -> calls.add(n));
            ping.submit(() -> calls.add(-n));
            assertTrue(calls.isEmpty());
            for (int t = 1; t <= 5; t++) {
                ping.tick();
                if (calls.size() == 2) {
                    ticks.add(t);
                    break;
                }
            }
            assertEquals(List.of(n, -n), calls);
            calls.clear();
        }
        assertTrue(ticks.size() >= 3);
    }
}
