package io.github.maltenn.skyblockultimate.core.render;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.render.SteadyBlocks.Rule;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.Set;
import java.util.concurrent.FutureTask;
import org.junit.jupiter.api.Test;

class SteadyBlockRegistryTest {
    @Test
    void mergesOnlyOpenHandles() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var registry = new SteadyBlockRegistry(thread);
        var first = registry.show(new Rule(Set.of("sunflower"), Set.of("wheat")));
        var other = new Rule(Set.of("rose_bush"), Set.of("wheat", "cocoa"));
        var second = registry.show(Rule.NONE);
        second.set(other);
        assertEquals(new Rule(Set.of("sunflower", "rose_bush"), Set.of("wheat", "cocoa")), registry.current());
        first.close();
        first.set(Rule.NONE);
        first.close();
        assertEquals(other, registry.current());
        second.close();
        assertSame(Rule.NONE, registry.current());
    }

    @Test
    void rejectsWorkerAccess() throws Exception {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var registry = new SteadyBlockRegistry(thread);
        var handle = registry.show(Rule.NONE);
        var task = new FutureTask<Void>(() -> {
            assertThrows(IllegalStateException.class, () -> registry.show(Rule.NONE));
            assertThrows(IllegalStateException.class, () -> handle.set(Rule.NONE));
            assertThrows(IllegalStateException.class, handle::close);
            assertThrows(IllegalStateException.class, registry::current);
            assertThrows(IllegalStateException.class, () -> registry.report(true));
            assertThrows(IllegalStateException.class, registry::available);
            return null;
        });
        Thread.startVirtualThread(task);
        task.get();
    }
}
