package io.github.maltenn.skyblockultimate.core.render;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.api.render.BreakCracks.Pace;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import org.junit.jupiter.api.Test;

class BreakCrackRegistryTest {
    @Test
    void newestPaceWinsAndClosingGivesItBack() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var registry = new BreakCrackRegistry(thread);
        var first = registry.show();
        var last = registry.show();
        assertEquals(Pace.NONE, registry.current());
        first.set(new Pace("minecraft:stone", 8));
        assertEquals(8, registry.current().ticks());
        last.set(new Pace("minecraft:clay", 20));
        assertEquals("minecraft:clay", registry.current().block());
        last.close();
        last.set(new Pace("minecraft:clay", 20));
        assertEquals("minecraft:stone", registry.current().block());
        first.set(Pace.NONE);
        assertEquals(Pace.NONE, registry.current());
    }

    @Test
    void cracksGrowEvenlyAndNeverFallBehindTheServer() {
        var pace = new Pace("minecraft:stone", 10);
        assertEquals(0, pace.stage(0, 0));
        assertEquals(1, pace.stage(50, 0));
        assertEquals(5, pace.stage(250, 2));
        assertEquals(7, pace.stage(250, 7));
        assertEquals(9, pace.stage(5_000, 3));
        assertEquals(4, pace.stage(-1, 4));
        assertEquals(4, Pace.NONE.stage(250, 4));
    }
}
