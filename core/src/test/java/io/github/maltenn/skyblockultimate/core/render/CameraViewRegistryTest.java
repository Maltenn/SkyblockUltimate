package io.github.maltenn.skyblockultimate.core.render;

import static io.github.maltenn.skyblockultimate.api.render.CameraViews.View.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;

class CameraViewRegistryTest {
    private final ClientThread thread = new ClientThread();
    private final CameraViewRegistry views = new CameraViewRegistry(thread);

    CameraViewRegistryTest() {
        thread.bindToCurrentThread();
    }

    @Test
    void newestRequestWinsUntilClosed() {
        assertTrue(views.skipped().isEmpty());
        var older = views.skip(FRONT);
        var newer = views.skip(BACK);
        assertEquals(2, views.handles());
        assertEquals(BACK, views.skipped().orElseThrow());
        newer.set(FRONT);
        assertEquals(FRONT, views.skipped().orElseThrow());
        newer.set(BACK);
        newer.close();
        newer.set(BACK);
        newer.close();
        assertEquals(FRONT, views.skipped().orElseThrow());
        assertEquals(1, views.handles());
        older.close();
        assertTrue(views.skipped().isEmpty());
        assertEquals(0, views.handles());
    }

    @Test
    void allAccessIsClientThreadOnly() {
        var handle = views.skip(FRONT);
        CompletableFuture.runAsync(() -> {
            assertThrows(IllegalStateException.class, () -> views.skip(BACK));
            assertThrows(IllegalStateException.class, () -> handle.set(BACK));
            assertThrows(IllegalStateException.class, handle::close);
            assertThrows(IllegalStateException.class, views::skipped);
            assertThrows(IllegalStateException.class, views::handles);
            assertThrows(IllegalStateException.class, views::available);
            assertThrows(IllegalStateException.class, () -> views.report(true));
        }).join();
        assertFalse(views.available());
        assertEquals(FRONT, views.skipped().orElseThrow());
    }
}
