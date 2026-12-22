package io.github.maltenn.skyblockultimate.core.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.CameraInput.Lock;
import io.github.maltenn.skyblockultimate.api.world.CameraLockReleased;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;

class CameraLockRegistryTest {
    private final ClientThread thread = new ClientThread();
    private final List<CameraLockReleased> events = new ArrayList<>();
    private final CameraLockRegistry input = new CameraLockRegistry(thread, events::add);
    private static final Lock YAW = new Lock(true, false, false);

    @Test
    void mergeReleaseReuseAndClose() {
        thread.bindToCurrentThread();
        input.released("menu");
        input.lock(new Lock(false, false, true));
        var a = input.lock(YAW);
        assertEquals(YAW, input.current());
        var b = input.lock(new Lock(false, true, true));
        assertEquals(new Lock(true, true, true), input.current());
        b.close();
        assertEquals(YAW, input.current());
        input.report(true, true);
        assertTrue(input.available());
        assertTrue(input.locked());
        input.released("menu");
        input.released("menu");
        assertFalse(input.locked());
        assertEquals(List.of(new CameraLockReleased("menu")), events);
        assertEquals(Lock.NONE, input.current());
        a.set(YAW);
        assertEquals(YAW, input.current());
        a.close();
        assertEquals(Lock.NONE, input.current());
    }

    @Test
    void offThreadWritesFail() {
        thread.bindToCurrentThread();
        var handle = input.lock(YAW);
        CompletableFuture.runAsync(() -> {
            assertThrows(IllegalStateException.class, () -> input.lock(YAW));
            assertThrows(IllegalStateException.class, () -> handle.set(Lock.NONE));
            assertThrows(IllegalStateException.class, handle::close);
            assertThrows(IllegalStateException.class, () -> input.report(true, true));
            assertThrows(IllegalStateException.class, () -> input.released("menu"));
        }).join();
    }
}
