package io.github.maltenn.skyblockultimate.platform.menu;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class CursorMemoryTest {
    @Test
    void reopenWithinTheWindowRestoresTheSpot() {
        CursorMemory memory = new CursorMemory();
        memory.leave(1500, 700, 1920, 1080, 1_000);
        assertArrayEquals(new double[] {1500, 700}, memory.restore(1920, 1080, 1_050, 500), 1e-9);
    }

    @Test
    void aResizedWindowKeepsTheSameShare() {
        CursorMemory memory = new CursorMemory();
        memory.leave(960, 270, 1920, 1080, 0);
        assertArrayEquals(new double[] {427, 120}, memory.restore(854, 480, 10, 500), 1e-9);
    }

    @Test
    void aLateReopenIsLeftCentred() {
        CursorMemory memory = new CursorMemory();
        memory.leave(100, 100, 1920, 1080, 0);
        assertNull(memory.restore(1920, 1080, 501, 500));
    }

    @Test
    void oneCloseRestoresOnce() {
        CursorMemory memory = new CursorMemory();
        memory.leave(100, 100, 1920, 1080, 0);
        memory.restore(1920, 1080, 5, 500);
        assertNull(memory.restore(1920, 1080, 6, 500));
    }

    @Test
    void nothingLeftOrForgottenRestoresNothing() {
        CursorMemory memory = new CursorMemory();
        assertNull(memory.restore(1920, 1080, 0, 500));
        memory.leave(100, 100, 1920, 1080, 0);
        memory.forget();
        assertNull(memory.restore(1920, 1080, 1, 500));
    }

    @Test
    void aSpotOutsideTheWindowIsPulledToItsEdge() {
        CursorMemory memory = new CursorMemory();
        memory.leave(-40, 5000, 1000, 1000, 0);
        assertArrayEquals(new double[] {0, 1000}, memory.restore(1000, 1000, 1, 500), 1e-9);
    }

    @Test
    void anEmptyWindowRestoresNothing() {
        CursorMemory memory = new CursorMemory();
        memory.leave(10, 10, 0, 0, 0);
        assertNull(memory.restore(1000, 1000, 1, 500));
    }
}
