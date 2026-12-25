package io.github.maltenn.skyblockultimate.domain.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class MobStateAreaTest {
    @Test
    void boundedSnapshotsSurviveRecording() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var catalog = new PatternCatalog();
        MobReader.register(catalog);
        var state = new MobState(new MobReader(catalog),
                new SimpleEventBus(thread, (a, b, e) -> { throw new AssertionError(e); }));
        var need = state.need();
        var p = new Vec3(-2, 3, 5);
        var read = new BlockArea(p, 2, 2, 2, List.of("a", "b", "c", "d", "e", "f", "g", "a"));
        assertEquals("f", read.at(-1, 3, 6).orElseThrow());
        assertEquals("c", read.at(-2, 4, 5).orElseThrow());
        assertTrue(read.at(0, 3, 5).isEmpty());
        assertFalse(read.contains(-3, 3, 5));
        state.watchArea(p, p.add(1024, 0, 0));
        assertTrue(state.areaRequests().isEmpty());
        var first = state.watchArea(p, p.add(1, 1, 1));
        state.watchArea(p, p.add(1023, 0, 0));
        state.watchArea(p, p.add(1023, 0, 0));
        assertEquals(2, state.areaRequests().size());
        var fact = new Facts.Entities("A", 0, 0, 0, List.of(AreaFact.encode(read)));
        state.accept((Facts.Entities) FactCodec.decode(FactCodec.encode(new TimedFact(3, fact))).fact());
        assertEquals(List.of(read), state.areas());
        first.close();
        first.close();
        assertTrue(state.areas().isEmpty());
        assertEquals(1, state.areaRequests().size());
        state.watchColumn(p.add(.1, 0, 0));
        var far = p.add(500, 0, 0);
        var column = state.watchColumn(far);
        for (int i = 1; i <= 32; i++) state.watchColumn(far.add(i, 0, 0));
        state.watchArea(p.add(0, 1, 0), p.add(1023, 1, 0));
        assertEquals(34, state.areaRequests().size());
        assertEquals(32, state.areaRequests().stream().filter(MobState.AreaRequest::far).count());
        var grass = new BlockArea(far, 1, 2, 1, List.of("minecraft:grass_block", "minecraft:air"));
        state.accept(new Facts.Entities("A", 0, 0, 0, List.of(AreaFact.encode(grass))));
        assertEquals(List.of(grass), state.areas());
        column.close();
        assertTrue(state.areas().isEmpty());
        assertEquals(33, state.areaRequests().size());
        state.watchColumn(far);
        assertEquals(34, state.areaRequests().size());
        need.close();
    }

    @Test
    void impossibleAreasAreNotAskedForAndNothingIsShownWithoutTheHook() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var catalog = new PatternCatalog();
        MobReader.register(catalog);
        var state = new MobState(new MobReader(catalog),
                new SimpleEventBus(thread, (a, b, e) -> { throw new AssertionError(e); }));
        var need = state.need();
        var p = new Vec3(0, 64, 0);
        for (var end : List.of(p.add(-1, 0, 0), p.add(0, .5, 0), p.add(0, 0, Double.NaN), p.add(1e12, 0, 0),
                p.add(1023, 1023, 1023))) {
            state.watchArea(p, end).close();
            state.watchArea(p, end);
        }
        for (var corner : List.of(p.add(0, .5, 0), p.add(0, 0, .5), new Vec3(0, Integer.MAX_VALUE, 0))) state.watchColumn(corner);
        assertTrue(state.areaRequests().isEmpty());
        state.watchArea(p, p);
        var read = new BlockArea(p, 1, 1, 1, List.of("minecraft:stone"));
        var facts = new Facts.Entities("A", 0, 0, 0, List.of(AreaFact.encode(read)));
        state.accept(facts);
        assertEquals(List.of(read), state.areas());
        state.areasAvailable(false);
        assertTrue(state.areas().isEmpty());
        state.accept(facts);
        assertTrue(state.areas().isEmpty());
        need.close();
    }

    @Test
    void oneBlockAtAnyDistance() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var catalog = new PatternCatalog();
        MobReader.register(catalog);
        var state = new MobState(new MobReader(catalog),
                new SimpleEventBus(thread, (a, b, e) -> { throw new AssertionError(e); }));
        state.need();
        var p = new Vec3(-170, 135, -200);
        var watch = state.watchBlock(p);
        assertEquals(List.of(new MobState.AreaRequest(p, 1, 1, 1, true)), state.areaRequests());
        var read = new BlockArea(p, 1, 1, 1, List.of("minecraft:blue_terracotta"));
        state.accept(new Facts.Entities("A", 0, 0, 0, List.of(AreaFact.encode(read))));
        assertEquals(List.of(read), state.areas());
        watch.close();
        assertTrue(state.areas().isEmpty());
    }
}
