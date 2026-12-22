package io.github.maltenn.skyblockultimate.domain.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import io.github.maltenn.skyblockultimate.domain.fact.FactCodec;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.TimedFact;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class BlockPoweredTest {
    private static final String ID = "minecraft:lever";

    private Facts.Entities read(String kind, Double power) {
        return new Facts.Entities("Me", 0, 64, 0, List.of(
                new SeenEntity(0, kind, ID, 1, 63, 2, 0, 0, null, null, null, power)));
    }

    @Test
    void onlyCurrentWatchedPlacedRowsSupplyPower() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var catalog = new PatternCatalog();
        MobReader.register(catalog);
        var state = new MobState(new MobReader(catalog),
                new SimpleEventBus(thread, (a, b, e) -> { throw new AssertionError(e); }));
        state.need();
        var pos = new Vec3(1, 63, 2);
        var on = new TimedFact(1, read(SeenEntity.BLOCK, 1.0));
        var recorded = FactCodec.decode(FactCodec.encode(on));
        assertEquals(on, recorded);
        var placed = (Facts.Entities) recorded.fact();
        state.accept(placed);
        assertTrue(state.blockPowered(pos).isEmpty());
        var watch = state.watchBlocks(Set.of(ID));
        state.accept(placed);
        assertTrue(state.blockPowered(pos).orElseThrow());
        state.accept(read(SeenEntity.BLOCK, 0.0));
        assertFalse(state.blockPowered(pos).orElseThrow());
        for (var row : List.of(read(SeenEntity.BLOCK, null), read(SeenEntity.BLOCK, 2.0),
                read(SeenEntity.WORN_BLOCK, 1.0))) {
            state.accept(placed);
            state.accept(row);
            assertTrue(state.blockPowered(pos).isEmpty());
        }
        state.accept(placed);
        watch.close();
        assertTrue(state.blockPowered(pos).isEmpty());
        state.watchBlocks(Set.of(ID));
        state.accept(placed);
        state.clear();
        assertTrue(state.blockPowered(pos).isEmpty());
        state.accept(placed);
        state.blockPoweredAvailable(false);
        assertFalse(state.blockPoweredAvailable());
        assertTrue(state.blockPowered(pos).isEmpty());
        assertEquals(1, state.blocks().size());
    }
}
