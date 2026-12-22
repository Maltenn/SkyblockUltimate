package io.github.maltenn.skyblockultimate.core.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.Map;
import org.junit.jupiter.api.Test;

class BlockLookRegistryTest {
    private final ClientThread thread = new ClientThread();
    private final BlockLookRegistry registry = new BlockLookRegistry(thread);

    @Test
    void latestOpenHandleWinsPerSource() {
        thread.bindToCurrentThread();
        var first = registry.show(Map.of("gray_carpet", "red_carpet", "white_carpet", "red_carpet"));
        var last = registry.show(Map.of("minecraft:gray_carpet", "lime_carpet"));
        assertEquals(Map.of("minecraft:gray_carpet", "minecraft:lime_carpet",
                "minecraft:white_carpet", "minecraft:red_carpet"), registry.current());
        first.set(Map.of("gray_carpet", "blue_carpet"));
        assertEquals(Map.of("minecraft:gray_carpet", "minecraft:lime_carpet"), registry.current());
        last.close();
        last.set(Map.of("gray_carpet", "black_carpet"));
        assertEquals(Map.of("minecraft:gray_carpet", "minecraft:blue_carpet"), registry.current());
        first.close();
        assertTrue(registry.current().isEmpty());
    }

    @Test
    void wrongThread() throws InterruptedException {
        thread.bindToCurrentThread();
        var handle = registry.show(Map.of());
        Thread.startVirtualThread(thread::bindToCurrentThread).join();
        assertThrows(IllegalStateException.class, registry::current);
        assertThrows(IllegalStateException.class, () -> registry.show(Map.of()));
        assertThrows(IllegalStateException.class, () -> handle.set(Map.of()));
        assertThrows(IllegalStateException.class, handle::close);
        assertThrows(IllegalStateException.class, () -> registry.report(true));
        assertThrows(IllegalStateException.class, registry::available);
    }
}
