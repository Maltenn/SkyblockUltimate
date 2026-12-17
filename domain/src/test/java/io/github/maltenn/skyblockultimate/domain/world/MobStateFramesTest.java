package io.github.maltenn.skyblockultimate.domain.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.*;
import org.junit.jupiter.api.Test;

class MobStateFramesTest {
    private static SeenEntity row(int id, String item, String data) {
        return new SeenEntity(id, SeenEntity.ITEM_FRAME, item, id, 64, 0, 0, 0, data, null);
    }

    @Test
    void onlyWatchedValidFramesNearestFirst() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var catalog = new PatternCatalog();
        MobReader.register(catalog);
        var state = new MobState(new MobReader(catalog),
                new SimpleEventBus(thread, (a, b, e) -> { throw new AssertionError(e); }));
        var need = state.need();
        var first = state.watchFrames(Set.of("minecraft:arrow"));
        var second = state.watchFrames(Set.of("minecraft:arrow"));
        var read = new Facts.Entities("Me", 0, 64, 0, List.of(
                row(8, "minecraft:arrow", "3:down"), row(1, "minecraft:arrow", "7:east"),
                row(2, "minecraft:stone", "0:north"), row(3, "minecraft:arrow", null),
                row(4, "minecraft:arrow", "8:up"), row(5, "minecraft:arrow", "1:bad"),
                row(6, "minecraft:arrow", "x"), row(7, "minecraft:arrow", "x:up")));
        first.close();
        first.close();
        assertEquals(Set.of("minecraft:arrow"), state.watchedFrames());
        state.accept(read);
        assertEquals(List.of(new FramedItem(1, "minecraft:arrow", 15, new Vec3(1, 64, 0), "east"),
                new FramedItem(8, "minecraft:arrow", 3, new Vec3(8, 64, 0), "down")), state.framedItems());
        second.close();
        state.accept(read);
        assertTrue(state.framedItems().isEmpty());
        assertTrue(state.watchedFrames().isEmpty());
        state.watchFrames(Set.of("minecraft:arrow"));
        state.framedItemsAvailable(false);
        state.accept(read);
        assertTrue(state.framedItems().isEmpty());
        need.close();
    }
}
