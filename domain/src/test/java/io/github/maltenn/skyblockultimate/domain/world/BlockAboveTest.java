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

class BlockAboveTest {
    @Test
    void onlyLatestPlacedRowsSupplyAboveIds() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var catalog = new PatternCatalog();
        MobReader.register(catalog);
        var state = new MobState(new MobReader(catalog),
                new SimpleEventBus(thread, (a, b, e) -> { throw new AssertionError(e); }));
        var need = state.need();
        String ice = "minecraft:ice";
        state.watchBlocks(Set.of(ice));
        var pos = new Vec3(1, 63, 2);
        var read = new Facts.Entities("Me", 0, 64, 0, List.of(
                new SeenEntity(0, SeenEntity.BLOCK, ice, 1, 63, 2, 1, 1, "minecraft:air", null)));
        state.accept(read);
        assertTrue(state.blockAboveAvailable());
        assertEquals("minecraft:air", state.blockAbove(pos).orElseThrow());
        assertTrue(state.blockAbove(new Vec3(0, 63, 2)).isEmpty());
        state.accept(new Facts.Entities("Me", 0, 64, 0, List.of(
                new SeenEntity(0, SeenEntity.BLOCK, ice, 1, 63, 2, 1, 1))));
        assertTrue(state.blockAbove(pos).isEmpty());
        state.accept(read);
        need.close();
        assertTrue(state.blockAbove(pos).isEmpty());
        state.need();
        state.blockAboveAvailable(false);
        state.accept(read);
        assertTrue(state.blockAbove(pos).isEmpty());
        assertEquals(1, state.blocks().size());
    }
}
