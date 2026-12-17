package io.github.maltenn.skyblockultimate.domain.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MobStateWideTest {
    @Test
    void wideRequestsShareCountsAndShrinkIndependently() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var catalog = new PatternCatalog();
        MobReader.register(catalog);
        var state = new MobState(new MobReader(catalog),
                new SimpleEventBus(thread, (a, b, e) -> { throw new AssertionError(e); }));
        var first = state.watchBlocks(Set.of("a"), 5, 20);
        var second = state.watchBlocks(Set.of("a", "b"), 40, -1);
        assertEquals(Set.of("a", "b"), state.watchedBlocks());
        assertEquals(new MobState.Wide(Set.of("a", "b"), 32, 12), state.wideReach().orElseThrow());
        second.close();
        second.close();
        assertEquals(new MobState.Wide(Set.of("a"), 12, 12), state.wideReach().orElseThrow());
        assertEquals(Set.of("a"), state.watchedBlocks());
        first.close();
        assertTrue(state.wideReach().isEmpty());
        assertTrue(state.watchedBlocks().isEmpty());
    }
}
