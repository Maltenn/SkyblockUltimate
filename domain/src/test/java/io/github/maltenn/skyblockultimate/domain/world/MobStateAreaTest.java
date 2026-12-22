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
        need.close();
    }
}
