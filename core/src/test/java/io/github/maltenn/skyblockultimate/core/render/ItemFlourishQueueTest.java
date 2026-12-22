package io.github.maltenn.skyblockultimate.core.render;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.render.ItemFlourish.Request;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.concurrent.FutureTask;
import org.junit.jupiter.api.Test;

class ItemFlourishQueueTest {
    private final ClientThread thread = new ClientThread();
    private final ItemFlourishQueue queue = new ItemFlourishQueue(thread);
    private final Request mask = new Request("BONZO_MASK", "totem", true, true, true);

    @Test
    void takeDrainsOnlyNewest() {
        thread.bindToCurrentThread();
        queue.play(mask);
        var pet = new Request("PET:PHOENIX", "totem", false, true, false);
        queue.play(pet);
        assertSame(pet, queue.take().orElseThrow());
        assertTrue(queue.take().isEmpty());
        assertFalse(queue.available());
        queue.report(true);
        assertTrue(queue.available());
        queue.report(false);
        assertFalse(queue.available());
    }

    @Test
    void confinedToClientThread() throws Exception {
        thread.bindToCurrentThread();
        var task = new FutureTask<Void>(() -> {
            assertThrows(IllegalStateException.class, () -> queue.play(mask));
            assertThrows(IllegalStateException.class, queue::take);
            assertThrows(IllegalStateException.class, queue::available);
            assertThrows(IllegalStateException.class, () -> queue.report(true));
            return null;
        });
        Thread.startVirtualThread(task);
        task.get();
    }
}
