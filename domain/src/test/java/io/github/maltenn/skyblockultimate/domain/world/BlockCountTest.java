package io.github.maltenn.skyblockultimate.domain.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class BlockCountTest {
    private static final String ID = "minecraft:sea_pickle";

    private Facts.Entities read(String kind, Long count) {
        return new Facts.Entities("Me", 0, 64, 0, List.of(
                new SeenEntity(0, kind, ID, 1, 63, 2, 0, 0, null, count)));
    }

    @Test
    void onlyCurrentWatchedPlacedRowsSupplyCounts() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var catalog = new PatternCatalog();
        MobReader.register(catalog);
        var state = new MobState(new MobReader(catalog),
                new SimpleEventBus(thread, (a, b, e) -> { throw new AssertionError(e); }));
        state.need();
        var watch = state.watchBlocks(Set.of(ID));
        var pos = new Vec3(1, 63, 2);
        var placed = read(SeenEntity.BLOCK, 4L);
        for (var other : List.of(read(SeenEntity.BLOCK, null), read(SeenEntity.WORN_BLOCK, 3L),
                read(SeenEntity.CARRIED_BLOCK, 2L))) {
            state.accept(placed);
            assertEquals(4, state.blockCount(pos).orElseThrow());
            state.accept(other);
            assertTrue(state.blockCount(pos).isEmpty());
        }
        state.accept(placed);
        state.clear();
        assertTrue(state.blockCount(pos).isEmpty());
        state.accept(placed);
        watch.close();
        assertTrue(state.blockCount(pos).isEmpty());
        state.watchBlocks(Set.of(ID));
        state.accept(placed);
        state.blockCountAvailable(false);
        assertFalse(state.blockCountAvailable());
        assertTrue(state.blockCount(pos).isEmpty());
        assertEquals(1, state.blocks().size());
    }
}
