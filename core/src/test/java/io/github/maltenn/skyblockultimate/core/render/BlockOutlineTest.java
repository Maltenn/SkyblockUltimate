package io.github.maltenn.skyblockultimate.core.render;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.render.BlockOutlines;
import io.github.maltenn.skyblockultimate.api.render.BlockOutlines.Look;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import org.junit.jupiter.api.Test;

class BlockOutlineTest {
    @Test void clampsAndKeepsPriorityAcrossUpdates() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var values = new ValueRegistry(thread);
        var registry = new BlockOutlineRegistry(thread, values.publish(BlockOutlines.AVAILABLE));
        assertFalse(registry.available());
        registry.report(true);
        assertTrue(values.get(BlockOutlines.AVAILABLE).orElseThrow());
        var a = registry.show(new Look(-1, 0, 150, -1, 99, false));
        assertEquals(new Look(0xffffff, 0, 100, 0, 8, false), registry.current());
        var b = registry.show(new Look(0, 1, -10, 105, 0, true));
        var next = new Look(1, 2, 0, 33, 2, true);
        a.set(next);
        assertEquals(new Look(0, 1, 0, 100, .5, true), registry.current());
        b.close();
        b.set(next);
        b.close();
        assertEquals(next, registry.current());
        a.close();
        assertNull(registry.current());
        registry.report(false);
        assertFalse(values.get(BlockOutlines.AVAILABLE).orElseThrow());
    }

    @Test void glidesFromVisiblePositionAndSnapsWhenFarOrReduced() {
        var first = OutlineGlide.target(null, 4, 5, 6, 0, true);
        var second = OutlineGlide.target(first, 5, 5, 6, 100, true);
        assertEquals(4, second.xAt(100));
        assertEquals(4.5, second.xAt(140));
        assertEquals(5, second.xAt(180));
        var third = OutlineGlide.target(second, 5, 6, 6, 140, true);
        assertEquals(4.5, third.xAt(140));
        assertEquals(5.5, third.yAt(180));
        assertEquals(10, OutlineGlide.target(third, 5, 6, 10, 150, true).zAt(150));
        assertEquals(7, OutlineGlide.target(third, 5, 6, 7, 150, false).zAt(150));
    }
}
