package io.github.maltenn.skyblockultimate.features.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CaveInTest {
    @Test
    void repeatedEntryPreservesEdges() {
        CaveIn cave = new CaveIn();
        cave.entered(0);
        assertEquals(60, cave.tick(0).left());
        cave.entered(40_000);
        assertEquals(new CaveIn.Tick(15, 45, true, false), cave.tick(45_000));
        assertFalse(cave.tick(46_000).warn());
        assertTrue(cave.tick(60_000).closed());
        assertEquals(new CaveIn.Tick(0, 61, false, false), cave.tick(61_000));
    }

    @Test
    void zeroDisablesWarning() {
        CaveIn cave = new CaveIn();
        cave.configure(30, 0);
        cave.entered(0);
        assertFalse(cave.tick(29_000).warn());
        assertFalse(cave.tick(30_000).warn());
    }
}
