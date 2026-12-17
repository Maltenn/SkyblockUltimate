package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class XpBurstTest {
    private final XpBurst burst = new XpBurst();

    private void add(long amount, String source, long progress, long now) {
        burst.add(amount, source, OptionalLong.of(progress), OptionalLong.of(100), now);
    }

    @Test
    void quietWindowRestartsAndKeepsIndividualGains() {
        burst.configure(3, 0);
        add(2, "Pet Score", 96, 0);
        add(5, "Fairy Souls", 1, 2500);
        burst.markLevel(OptionalLong.of(7), 2500);
        add(3, "Pet Score", 4, 5000);
        assertTrue(burst.due(7999).isEmpty());
        var result = burst.due(8000).orElseThrow();
        assertEquals(10, result.total());
        assertEquals(List.of("Pet Score", "Fairy Souls"), List.copyOf(result.sources().keySet()));
        assertEquals(new XpBurst.Source(5, 2), result.sources().get("Pet Score"));
        assertEquals(3, result.gains().size());
        assertEquals(96, result.firstProgress().orElseThrow());
        assertEquals(4, result.lastProgress().orElseThrow());
        assertTrue(result.crossed());
        assertTrue(burst.due(9000).isEmpty());
    }

    @Test
    void hardLimitEvenWhenStillBusy() {
        burst.configure(3, 0);
        for (int i = 0; i < 20; i++) add(1, "Collections", i, i * 1000);
        assertTrue(burst.due(19999).isEmpty());
        assertEquals(20, burst.due(20000).orElseThrow().total());
    }

    @Test
    void smallGainsNeedAQualifyingNeighbour() {
        burst.configure(1, 5);
        add(2, "Collections", 2, 0);
        assertTrue(burst.due(1000).isEmpty());
        assertFalse(burst.open());
        add(2, "Collections", 4, 1100);
        add(5, "Fairy Souls", 9, 1200);
        assertEquals(7, burst.due(2200).orElseThrow().total());
    }
}
