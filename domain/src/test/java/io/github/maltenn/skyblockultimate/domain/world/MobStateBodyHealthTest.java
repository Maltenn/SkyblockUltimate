package io.github.maltenn.skyblockultimate.domain.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MobStateBodyHealthTest {
    private static final String TYPE = "minecraft:magma_cube";
    private static final SeenEntity OLD = new SeenEntity(1, SeenEntity.BODY, TYPE, 1, 64, 0, 8, 8, null, 1L);
    private static final SeenEntity LIVE = new SeenEntity(2, SeenEntity.BODY, TYPE, 80, 64, 0, 15, 15,
            null, 2L, 50_000d, 1024d);

    @Test
    void watchedBodiesPreserveBothReadings() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var catalog = new PatternCatalog();
        MobReader.register(catalog);
        var events = new SimpleEventBus(thread, (a, b, e) -> { throw new AssertionError(e); });
        var state = new MobState(new MobReader(catalog), events);
        state.need();
        state.watchBodies(Set.of(TYPE));
        state.accept(new Facts.Entities("Me", 0, 64, 0, List.of(LIVE, OLD)));
        assertTrue(state.bodies().getFirst().health().isEmpty());
        assertTrue(state.bodies().getFirst().maxHealth().isEmpty());
        assertEquals(50_000, state.bodies().getLast().health().orElseThrow());
        assertEquals(1024, state.bodies().getLast().maxHealth().orElseThrow());
    }

    @Test
    void recordingsWithAndWithoutHealth() {
        var fact = new TimedFact(1, new Facts.Entities("Me", 0, 64, 0, List.of(LIVE)));
        assertEquals(fact, FactCodec.decode(FactCodec.encode(fact)));
        String old = FactCodec.encode(new TimedFact(2, new Facts.Entities("Me", 0, 64, 0, List.of(OLD))));
        assertFalse(old.contains("health"));
        assertFalse(old.contains("maxHealth"));
        var body = ((Facts.Entities) FactCodec.decode(old).fact()).entities().getFirst();
        assertNull(body.health());
        assertNull(body.maxHealth());
    }
}
