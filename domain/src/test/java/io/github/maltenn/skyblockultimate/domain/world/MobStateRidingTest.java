package io.github.maltenn.skyblockultimate.domain.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.world.Ride;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class MobStateRidingTest {
    @Test
    void onlyTheLatestReadLinksSeatsToRidersWithoutChangingMobs() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var catalog = new PatternCatalog();
        MobReader.register(catalog);
        var reader = new MobReader(catalog);
        var state = new MobState(reader, new SimpleEventBus(thread, (a, b, e) -> { throw new AssertionError(e); }));
        var need = state.need();
        var rider = new SeenEntity(4, SeenEntity.MOB, null, 1, 64, 0, 1, 3);
        var tag = new SeenEntity(5, SeenEntity.NAME_TAG, "☠ Voidgloom Seraph 175M❤", 1, 67, 0, .5, 2);
        var plain = new Facts.Entities("Me", 0, 64, 0, List.of(rider, tag));
        var mounted = new Facts.Entities("Me", 0, 64, 0, List.of(rider, tag, seat("rider:4")));
        assertFalse(reader.read(plain).isEmpty());
        assertEquals(reader.read(plain), reader.read(mounted));
        assertTrue(state.ridingAvailable());
        state.accept(mounted);
        assertEquals(new Ride(7, "minecraft:armor_stand", 60), state.riding(4).orElseThrow());
        state.accept(plain);
        assertTrue(state.riding(4).isEmpty());
        state.accept(new Facts.Entities("Me", 0, 64, 0, List.of(rider, seat("other:4"), seat("rider:x"), seat(null))));
        assertTrue(state.riding(4).isEmpty());
        state.accept(mounted);
        state.clear();
        assertTrue(state.riding(4).isEmpty());
        state.ridingAvailable(false);
        assertFalse(state.ridingAvailable());
        need.close();
    }

    private static SeenEntity seat(String link) {
        return new SeenEntity(7, SeenEntity.RIDE, "minecraft:armor_stand", 1, 63, 0, 1, 2, link, 60L);
    }
}
