package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class SweepBlockTest {
    private final SweepBlock block = new SweepBlock();
    private static final String START = "Sweep Details: 1,204.5∮ Sweep";
    private static final String TREE = "  Dark Oak Tree Toughness: 0 35 Logs";
    private static final String THROW = " Axe throw: -40% Sweep 21 Logs";
    private static final String STYLE = " Wrong Style: -50% Sweep 10.5 Logs Trunk first!";

    @Test
    void headerOnlyAndTimeout() {
        block.accept(START, 10);
        assertTrue(block.expire(1009).isEmpty());
        var reading = block.expire(1010).orElseThrow();
        assertEquals(1204.5, reading.sweep());
        assertEquals("unknown", reading.tree());
        assertNull(reading.logs());
        assertTrue(block.expire(2000).isEmpty());
    }

    @Test
    void unrelatedBeforeAndAfterTree() {
        block.accept("Sweep Details: ∮88 Sweep", 0);
        assertTrue(block.accept("Other message", 100).isEmpty());
        block.accept(TREE, 500);
        assertTrue(block.expire(1100).isEmpty());
        var swing = block.accept("Done", 1200).orElseThrow();
        assertEquals("dark_oak", swing.tree());
        assertEquals(88, swing.sweep());
        assertEquals(35.0, swing.logs());
        assertTrue(swing.clean());
    }

    @Test
    void nextHeaderAndIndividualPenalties() {
        block.accept("Sweep Details: 12 Sweep", 0);
        block.accept(TREE, 0);
        block.accept(THROW, 0);
        var first = block.accept(START, 1).orElseThrow();
        assertEquals(12, first.sweep());
        assertTrue(first.thrown());
        assertEquals(-40, first.penalties().getFirst().percent());
        block.accept(TREE, 1);
        block.accept(STYLE, 1);
        var second = block.expire(1001).orElseThrow();
        assertTrue(second.wrongStyle());
        assertFalse(second.thrown());
        assertEquals("Trunk first!", second.tip());
    }

    @Test
    void orderedPenaltiesAndJunk() {
        for (String line : new String[]{"[VIP] A: " + START, "Name: " + START, TREE, "?", "", THROW,
                "Sweep Details: " + "9".repeat(400) + " Sweep"}) assertTrue(block.accept(line, 0).isEmpty());
        assertTrue(block.expire(1000).isEmpty());
        for (String line : new String[]{START, TREE, THROW, STYLE}) block.accept(line, 2000);
        var swing = block.expire(3000).orElseThrow();
        assertEquals("throw+style", swing.penalty());
        assertEquals(10.5, swing.logs());
        assertEquals(24.5, swing.lost());
        assertEquals(21, swing.penalties().getFirst().logsAfter());
    }
}
