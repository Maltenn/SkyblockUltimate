package io.github.maltenn.skyblockultimate.domain.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.FactCodec;
import io.github.maltenn.skyblockultimate.domain.fact.TimedFact;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.*;
import org.junit.jupiter.api.Test;

class MobStateWornTest {
    @Test
    void watchedOnlyNearestFirstAndReleasedImmediately() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var catalog = new PatternCatalog();
        MobReader.register(catalog);
        var mobs = new MobState(new MobReader(catalog),
                new SimpleEventBus(thread, (a, b, e) -> { throw new AssertionError(e); }));
        var need = mobs.need();
        var both = mobs.watchWorn(Set.of("A", "B"));
        var one = mobs.watchWorn(Set.of("A"));
        var read = new Facts.Entities("Me", 0, 64, 0, List.of(
                new SeenEntity(1, SeenEntity.WORN_ITEM, "A", 5, 64, 0, 1, 2, null, null),
                new SeenEntity(2, SeenEntity.WORN_ITEM, "B", 2, 64, 0, 1, 2, "sight", 6L),
                new SeenEntity(3, SeenEntity.WORN_ITEM, "C", 0, 64, 0, 1, 2, "sight", 9L)));
        var timed = new TimedFact(3, read);
        assertEquals(timed, FactCodec.decode(FactCodec.encode(timed)));
        mobs.accept(read);
        var far = new WornItem(1, "A", new Vec3(5, 64, 0), false, OptionalLong.empty());
        assertEquals(List.of(new WornItem(2, "B", new Vec3(2, 64, 0), true, OptionalLong.of(6)), far), mobs.wornItems());
        both.close();
        both.close();
        assertEquals(Set.of("A"), mobs.watchedWorn());
        assertEquals(List.of(far), mobs.wornItems());
        mobs.wornItemsAvailable(false);
        assertTrue(mobs.wornItems().isEmpty());
        mobs.accept(read);
        assertTrue(mobs.wornItems().isEmpty());
        one.close();
        assertTrue(mobs.watchedWorn().isEmpty());
        need.close();
    }

    @Test
    void carriedBlocksAreReadWithoutPlacedOnes() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var catalog = new PatternCatalog();
        MobReader.register(catalog);
        var mobs = new MobState(new MobReader(catalog),
                new SimpleEventBus(thread, (a, b, e) -> { throw new AssertionError(e); }));
        var need = mobs.need();
        var watch = mobs.watchCarried(Set.of("minecraft:end_portal_frame"));
        assertTrue(mobs.watchedBlocks().isEmpty());
        var read = new Facts.Entities("Me", 0, 64, 0, List.of(
                new SeenEntity(1, SeenEntity.CARRIER, "minecraft:end_portal_frame", 5, 64, 0, 0.6, 2.9),
                new SeenEntity(2, SeenEntity.CARRIER, "minecraft:end_portal_frame", 2, 64, 0, 0.6, 2.9, "sight", null),
                new SeenEntity(3, SeenEntity.CARRIER, "minecraft:dirt", 1, 64, 0, 0.6, 2.9, "sight", null)));
        var timed = new TimedFact(3, read);
        assertEquals(timed, FactCodec.decode(FactCodec.encode(timed)));
        mobs.accept(read);
        assertEquals(List.of(2, 1), mobs.carriedBlocks().stream().map(c -> c.id()).toList());
        assertEquals(List.of(true, false), mobs.carriedBlocks().stream().map(c -> c.inSight()).toList());
        assertTrue(mobs.blocks().isEmpty());
        mobs.carriedBlocksAvailable(false);
        mobs.accept(read);
        assertTrue(mobs.carriedBlocks().isEmpty());
        watch.close();
        assertTrue(mobs.watchedCarried().isEmpty());
        need.close();
    }
}
