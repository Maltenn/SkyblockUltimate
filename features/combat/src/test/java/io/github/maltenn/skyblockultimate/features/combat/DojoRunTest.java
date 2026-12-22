package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class DojoRunTest {
    @Test void transitions() {
        var run = new DojoRun();
        run.chat(io.github.maltenn.skyblockultimate.api.skyblock.DojoPatterns.START.examples().getFirst(), 0);
        assertEquals(DojoRun.Phase.ARENA, run.phase);
        run.chat("Test of Force OBJECTIVES", 1);
        run.sidebar(List.of("Points: -10"), 2);
        assertEquals(-10L, run.points);
        run.chat("Test of Force OBJECTIVES", 3);
        assertNull(run.points);
        run.sidebar(List.of("Challenge: Swiftness", "Points: 1,040"), 4);
        assertEquals(DojoTest.Swiftness, run.test);
        run.chat("CHALLENGE COMPLETED", 5);
        run.sidebar(List.of("Challenge: Swiftness", "Points: 1,040"), 6);
        assertEquals(DojoRun.Phase.ENDED, run.phase);
        assertEquals(1040L, run.points);
    }

    @Test void abandonment() {
        var run = new DojoRun();
        run.sidebar(List.of("Challenge: Force"), 1);
        run.sidebar(List.of(), 2);
        run.tick(5001);
        assertTrue(run.active());
        run.tick(5002);
        assertEquals(DojoRun.Phase.ABANDONED, run.phase);
        run.chat("Test of Control OBJECTIVES", 6000);
        run.chat(io.github.maltenn.skyblockultimate.api.skyblock.DojoPatterns.PROTECTION.examples().getLast(), 6001);
        assertEquals(DojoRun.Phase.ABANDONED, run.phase);
    }
}
