package io.github.maltenn.skyblockultimate.domain.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MobStateBodiesTest {
    private final SimpleEventBus events;
    private final MobState state;
    private static final String TYPE = "minecraft:shulker";
    private static final SeenEntity BODY = new SeenEntity(4, SeenEntity.BODY, TYPE, 2, 64, 0, 1, 1, "green", 9L);

    MobStateBodiesTest() {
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
    void watchedTypesRequireDemandAndSurviveUntilLastClose() {
        var read = scan(new SeenEntity(5, SeenEntity.BODY, TYPE, 8, 64, 0, 1, 1),
                new SeenEntity(6, SeenEntity.BODY, "minecraft:frog", 1, 64, 0, 1, 1), BODY);
        var fact = new TimedFact(1, read);
        assertEquals(fact, FactCodec.decode(FactCodec.encode(fact)));
        var first = state.watchBodies(Set.of(TYPE));
        state.accept(read);
        assertTrue(state.bodies().isEmpty());
        var need = state.need();
        var second = state.watchBodies(Set.of(TYPE));
        state.accept(read);
        first.close();
        first.close();
        assertEquals(Set.of(TYPE), state.watchedBodies());
        var pos = new Vec3(2, 64, 0);
        assertEquals(2, state.bodies().size());
        assertEquals(new BodySeen(4, TYPE, "green", pos, Box.around(pos, 1, 1)), state.bodies().getFirst());
        assertEquals("", state.bodies().getLast().variant());
        second.close();
        assertTrue(state.bodies().isEmpty());
        state.accept(read);
        assertTrue(state.bodies().isEmpty());
        state.watchBodies(Set.of(TYPE));
        state.accept(read);
        need.close();
        assertTrue(state.bodies().isEmpty());
        assertTrue(state.bodiesAvailable());
        state.bodiesAvailable(false);
        assertFalse(state.bodiesAvailable());
    }

    @Test
    void extraTypeFactCannotCancelDeath() {
        var deaths = new ArrayList<MobDied>();
        events.subscribe(Id.of("test"), MobDied.class, EventPriority.NORMAL, deaths::add);
        state.need();
        state.watchBodies(Set.of(TYPE));
        state.accept(scan(new SeenEntity(4, SeenEntity.MOB, null, 2, 64, 0, 1, 1),
                new SeenEntity(7, SeenEntity.NAME_TAG, "[Lv10] Zombie 1/100❤", 2, 65, 0, .5, 2)));
        state.accept(scan(BODY, new SeenEntity(4, SeenEntity.DEAD, null, 2, 64, 0, 0, 0)));
        assertEquals(1, deaths.size());
        assertTrue(deaths.getFirst().confirmed());
    }

    @Test
    void inferredLowHealthLossIsUnconfirmed() {
        var deaths = new ArrayList<MobDied>();
        events.subscribe(Id.of("test"), MobDied.class, EventPriority.NORMAL, deaths::add);
        state.need();
        state.accept(scan(new SeenEntity(4, SeenEntity.MOB, null, 2, 64, 0, 1, 1),
                new SeenEntity(7, SeenEntity.NAME_TAG, "[Lv10] Zombie 1/100❤", 2, 65, 0, .5, 2)));
        state.accept(scan());
        assertEquals(1, deaths.size());
        assertFalse(deaths.getFirst().confirmed());
    }

    @Test
    void theLastHitDoesNotHideAnInferredDeath() {
        var deaths = new ArrayList<MobDied>();
        events.subscribe(Id.of("test"), MobDied.class, EventPriority.NORMAL, deaths::add);
        state.need();
        state.accept(scan(new SeenEntity(4, SeenEntity.MOB, null, 2, 64, 0, 1, 1),
                new SeenEntity(7, SeenEntity.NAME_TAG, "[Lv10] Zombie 1/100❤", 2, 65, 0, .5, 2)));
        state.accept(scan(new SeenEntity(4, SeenEntity.HURT, TYPE, 2, 64, 0, 0, 0, "generic", 1L)));
        assertEquals(1, deaths.size());
    }

    @Test
    void equipmentAndLampFollowWatchesAndScans() {
        state.need();
        String lamp = "minecraft:redstone_lamp";
        var blocks = state.watchBlocks(Set.of(lamp), 12, 8);
        var bodies = state.watchBodies(Set.of(TYPE));
        var pos = new Vec3(2, 64, 0);
        var frame = scan(BODY, new SeenEntity(4, "armor", TYPE, 2,64,0,0,0,",minecraft:iron_chestplate,,",null),
                new SeenEntity(0, SeenEntity.BLOCK, lamp, 2,64,0,0,0), new SeenEntity(1,"lit",lamp,2,64,0,0,0));
        state.accept(frame);
        assertEquals(List.of("", "minecraft:iron_chestplate", "", ""), state.bodyArmor(4));
        assertTrue(state.blockLit(pos).orElseThrow());
        state.accept(scan());
        assertTrue(state.blockLit(pos).isEmpty());
        assertTrue(state.bodyArmor(4).isEmpty());
        state.accept(frame);
        blocks.close();
        bodies.close();
        assertTrue(state.blockLit(pos).isEmpty());
        assertTrue(state.bodyArmor(4).isEmpty());
    }

    @Test
    void unpairedOrUnavailableReadsStayUnknown() {
        state.need();
        String lamp = "minecraft:redstone_lamp";
        state.watchBlocks(Set.of(lamp), 12, 8);
        state.watchBodies(Set.of(TYPE));
        var equipment = new SeenEntity(4, "armor", TYPE, 2,64,0,0,0,",,,",null);
        var off = new SeenEntity(0, "lit", lamp, 2,64,0,0,0);
        var pos = new Vec3(2,64,0);
        state.accept(scan(equipment,off));
        assertTrue(state.bodyArmor(4).isEmpty());
        assertTrue(state.blockLit(pos).isEmpty());
        state.accept(scan(BODY,equipment,new SeenEntity(0,SeenEntity.BLOCK,lamp,2,64,0,0,0),off));
        assertEquals(List.of("","","",""),state.bodyArmor(4));
        assertFalse(state.blockLit(pos).orElseThrow());
        state.bodyArmorAvailable(false);
        state.blockLitAvailable(false);
        assertTrue(state.bodyArmor(4).isEmpty());
        assertTrue(state.blockLit(pos).isEmpty());
    }
}
