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

class BlockFacingTest {
    private static final String ID = "minecraft:orange_glazed_terracotta";

    private Facts.Entities read(String kind, Double facing) {
        return new Facts.Entities("Me", 0, 64, 0, List.of(
                new SeenEntity(0, kind, ID, 1, 63, 2, 0, 0, null, null, facing, null)));
    }

    @Test
    void onlyCurrentWatchedPlacedRowsSupplyFacings() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var catalog = new PatternCatalog();
        MobReader.register(catalog);
        var state = new MobState(new MobReader(catalog),
                new SimpleEventBus(thread, (a, b, e) -> { throw new AssertionError(e); }));
        state.need();
        var directions = List.of("north", "east", "south", "west");
        for (int i = 0; i < directions.size(); i++) {
            var timed = new TimedFact(1, read(SeenEntity.BLOCK, (double) i));
            var recorded = FactCodec.decode(FactCodec.encode(timed));
            assertEquals(timed, recorded);
            var subscription = state.watchBlocks(Set.of(ID));
            state.accept((Facts.Entities) recorded.fact());
            assertEquals(directions.get(i), state.blockFacing(new Vec3(1, 63, 2)).orElseThrow());
            subscription.close();
        }
        var watch = state.watchBlocks(Set.of(ID));
        var pos = new Vec3(1, 63, 2);
        var placed = read(SeenEntity.BLOCK, 0.0);
        for (var other : List.of(read(SeenEntity.BLOCK, null), read(SeenEntity.BLOCK, -1.0),
                read(SeenEntity.BLOCK, 4.0), read(SeenEntity.BLOCK, 1.5), read(SeenEntity.WORN_BLOCK, 3.0),
                read(SeenEntity.CARRIED_BLOCK, 2.0))) {
            state.accept(placed);
            assertEquals("north", state.blockFacing(pos).orElseThrow());
            state.accept(other);
            assertTrue(state.blockFacing(pos).isEmpty());
        }
        state.accept(placed);
        state.clear();
        assertTrue(state.blockFacing(pos).isEmpty());
        state.accept(placed);
        watch.close();
        assertTrue(state.blockFacing(pos).isEmpty());
        state.accept(placed);
        assertTrue(state.blockFacing(pos).isEmpty());
        state.watchBlocks(Set.of(ID));
        state.accept(placed);
        state.blockFacingAvailable(false);
        assertFalse(state.blockFacingAvailable());
        assertTrue(state.blockFacing(pos).isEmpty());
        assertEquals(1, state.blocks().size());
    }
}
