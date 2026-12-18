package io.github.maltenn.skyblockultimate.domain.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MobStateBobbersTest {
    private final SimpleEventBus events;
    private final MobState state;


    MobStateBobbersTest() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var catalog = new PatternCatalog();
        MobReader.register(catalog);
        events = new SimpleEventBus(thread, (a, b, e) -> { throw new AssertionError(e); });
        state = new MobState(new MobReader(catalog), events);
    }

    private static Facts.Entities scan(SeenEntity... entries) {
        return new Facts.Entities("Me", 0, 64, 0, List.of(entries));
    }

    @Test
    void keepsOwnershipAndPlayerClassificationOnlyForWatchedBodies() {
        state.need();
        state.watchBodies(Set.of("minecraft:fishing_bobber", "minecraft:player"));
        state.accept(scan(
                new SeenEntity(1, SeenEntity.BODY, "minecraft:fishing_bobber", 1, 64, 0, 1, 1, "own", 3L),
                new SeenEntity(2, SeenEntity.BODY, "minecraft:player", 2, 64, 0, 1, 1, "npc", 4L),
                new SeenEntity(3, SeenEntity.BODY, "minecraft:frog", 3, 64, 0, 1, 1)));
        assertEquals(List.of("own", "npc"), state.bodies().stream().map(BodySeen::variant).toList());
        assertTrue(state.bodies().getFirst().health().isEmpty());
    }
}
