package io.github.maltenn.skyblockultimate.core.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MarkerLookRegistryTest {
    private final ClientThread thread = new ClientThread();
    private final MarkerLookRegistry registry = new MarkerLookRegistry(thread);
    private final MarkerLook look = new MarkerLook(55, 0, 0, 0, true, 0, 0, "keep", true, "keep", 1, 64, 0, "keep");

    @Test
    void latestWholeMapWinsUntilClosed() {
        thread.bindToCurrentThread();
        assertSame(MarkerLook.KEEP, registry.look("route"));
        assertThrows(IllegalArgumentException.class, () -> registry.apply(Map.of("bad", look)));
        var first = registry.apply(Map.of("route", look));
        assertSame(look, registry.look("route"));
        assertSame(MarkerLook.KEEP, registry.look(null));
        assertSame(MarkerLook.KEEP, registry.look("bad"));
        var second = registry.apply(Map.of("race", look));
        assertSame(MarkerLook.KEEP, registry.look("route"));
        first.set(Map.of("personal", look));
        assertSame(MarkerLook.KEEP, registry.look("race"));
        first.close();
        assertSame(look, registry.look("race"));
        second.close();
        assertSame(MarkerLook.KEEP, registry.look("race"));
    }

    @Test
    void writesRequireClientThread() throws InterruptedException {
        thread.bindToCurrentThread();
        var handle = registry.apply(Map.of());
        Thread.startVirtualThread(thread::bindToCurrentThread).join();
        assertThrows(IllegalStateException.class, () -> registry.apply(Map.of()));
        assertThrows(IllegalStateException.class, () -> handle.set(Map.of()));
        assertSame(MarkerLook.KEEP, registry.look("route"));
    }
}
