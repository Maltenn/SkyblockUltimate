package io.github.maltenn.skyblockultimate.core.render;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.render.ScreenEffects.Drift;
import io.github.maltenn.skyblockultimate.api.render.ScreenEffects.Glow;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.concurrent.FutureTask;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ScreenEffectRegistryTest {
    private final ClientThread thread = new ClientThread();
    private final ScreenEffectRegistry registry = new ScreenEffectRegistry(thread);
    private final Drift drift = new Drift("wheat", 30, 9);

    @BeforeEach void bind() { thread.bindToCurrentThread(); }

    @Test void newestVisibleHandleWinsInOpeningOrder() {
        var first = registry.glow();
        var last = registry.glow();
        assertSame(Glow.NONE, registry.current());
        var strong = new Glow(Tone.ACCENT, 80);
        assertEquals(60, strong.percent());
        assertEquals(0, new Glow(Tone.ACCENT, -1).percent());
        last.set(strong);
        var weak = new Glow(Tone.SUCCESS, 10);
        first.set(weak);
        assertSame(strong, registry.current());
        last.set(Glow.NONE);
        assertSame(weak, registry.current());
        last.set(strong);
        last.close();
        last.close();
        last.set(strong);
        assertSame(weak, registry.current());
        first.close();
        assertEquals(0, registry.handles());
        assertSame(Glow.NONE, registry.current());
    }

    @Test void onePendingDriftAndClearAlsoSignalsRenderer() {
        assertEquals(new Drift("wheat", 24, 5), drift);
        var small = new Drift("melon", 0, -1);
        assertEquals(new Drift("melon", 1, 1), small);
        registry.drift(small);
        registry.drift(drift);
        assertSame(drift, registry.takeDrift());
        assertNull(registry.takeDrift());
        registry.drift(drift);
        registry.clear();
        assertNull(registry.takeDrift());
        registry.clear();
        assertEquals(2, registry.clears());
    }

    @Test void clientThreadOnly() throws Exception {
        var handle = registry.glow();
        var task = new FutureTask<Void>(() -> {
            assertThrows(IllegalStateException.class, registry::glow);
            assertThrows(IllegalStateException.class, () -> handle.set(Glow.NONE));
            assertThrows(IllegalStateException.class, handle::close);
            assertThrows(IllegalStateException.class, registry::current);
            assertThrows(IllegalStateException.class, registry::handles);
            assertThrows(IllegalStateException.class, () -> registry.drift(drift));
            assertThrows(IllegalStateException.class, registry::takeDrift);
            assertThrows(IllegalStateException.class, registry::clear);
            assertThrows(IllegalStateException.class, registry::clears);
            assertThrows(IllegalStateException.class, registry::available);
            assertThrows(IllegalStateException.class, () -> registry.report(true));
            return null;
        });
        Thread.startVirtualThread(task);
        task.get();
        assertFalse(registry.available());
        registry.report(true);
        assertTrue(registry.available());
    }
}
