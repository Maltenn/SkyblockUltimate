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

class MobStatePlayerProfilesTest {
    private final SimpleEventBus events;
    private final MobState state;
    private static final String TYPE = "minecraft:player";
    private static final String UUID = "00000000-0000-4000-8000-000000000001";

    MobStatePlayerProfilesTest() {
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

    private static SeenEntity profile(int id, String name, String uuid) {
        return new SeenEntity(id, SeenEntity.PLAYER_PROFILE, name, 2, 64, 0, 1, 1, uuid, null);
    }

    @Test
    void npcNamesUnderTheSameDemand() {
        var read = scan(new SeenEntity(2, SeenEntity.BODY, TYPE, 3, 64, 0, 1, 1, "npc", null),
                new SeenEntity(2, SeenEntity.NPC_NAME, "Blobbercyst ", 3, 64, 0, 0, 0));
        var need = state.need();
        state.accept(read);
        assertTrue(state.npcName(2).isEmpty());
        var watch = state.watchBodies(Set.of(TYPE));
        state.accept(read);
        assertEquals("Blobbercyst", state.npcName(2).orElseThrow());
        assertTrue(state.profile(2).isEmpty());
        assertEquals(1, state.bodies().size());
        assertTrue(state.nearby().isEmpty());
        state.accept(scan());
        assertTrue(state.npcName(2).isEmpty());
        state.accept(read);
        watch.close();
        assertTrue(state.npcName(2).isEmpty());
        need.close();
    }

    @Test
    void onlyRealPlayersUnderDemand() {
        var read = scan(new SeenEntity(1, SeenEntity.BODY, TYPE, 2, 64, 0, 1, 1, "real", null),
                new SeenEntity(2, SeenEntity.BODY, TYPE, 3, 64, 0, 1, 1, "npc", null),
                profile(1, "Name", UUID), profile(2, "Friend", UUID), profile(3, " ", UUID), profile(4, "a".repeat(17), UUID),
                profile(5, "Friend", "invalid"), profile(6, "Friend", null));
        var need = state.need();
        state.accept(read);
        assertFalse(state.profilesAvailable());
        assertTrue(state.profile(1).isEmpty());
        var watch = state.watchBodies(Set.of(TYPE));
        state.accept(read);
        assertTrue(state.profilesAvailable());
        assertEquals(new PlayerProfile(1, "Name", UUID), state.profile(1).orElseThrow());
        for (int i = 2; i <= 6; i++) assertTrue(state.profile(i).isEmpty());
        assertEquals(2, state.bodies().size());
        assertTrue(state.nearby().isEmpty());
        assertTrue(state.nameTags().isEmpty());
        state.accept(scan());
        assertTrue(state.profile(1).isEmpty());
        state.accept(read);
        watch.close();
        assertTrue(state.profile(1).isEmpty());
        state.watchBodies(Set.of(TYPE));
        state.accept(read);
        state.clear();
        assertTrue(state.profile(1).isEmpty());
        state.accept(read);
        state.bodiesAvailable(false);
        assertFalse(state.profilesAvailable());
        assertTrue(state.profile(1).isEmpty());
        state.bodiesAvailable(true);
        state.accept(read);
        need.close();
        assertTrue(state.profile(1).isEmpty());
    }
}
