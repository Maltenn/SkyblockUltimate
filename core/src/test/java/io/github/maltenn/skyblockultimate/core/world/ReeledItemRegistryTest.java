package io.github.maltenn.skyblockultimate.core.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReeledItemRegistryTest {
    @Test
    void readsOnlyWhileSomebodyAsks() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var registry = new ReeledItemRegistry(thread);
        assertFalse(registry.wanted());
        var first = registry.need();
        var second = registry.need();
        first.close();
        first.close();
        assertTrue(registry.wanted());
        second.close();
        assertFalse(registry.wanted());
        assertEquals(List.of(), registry.current());
        assertFalse(registry.available());
        registry.report(true);
        assertTrue(registry.available());
    }
}
