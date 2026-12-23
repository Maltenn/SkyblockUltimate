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

class MobStateEncasedTest {
    private static SeenEntity row(int id, String block) {
        return new SeenEntity(id, SeenEntity.ENCASED_ITEM, "White Gift", id, 64, 0, 0, 0, block, null);
    }

    @Test
    void onlyWatchedBlocksNearestFirst() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var catalog = new PatternCatalog();
        MobReader.register(catalog);
        var events = new SimpleEventBus(thread, (a, b, e) -> { throw new AssertionError(e); });
        var state = new MobState(new MobReader(catalog), events);
        var need = state.need();
        var ice = state.watchEncased(Set.of("minecraft:ice"));
        var read = new Facts.Entities("Me", 0, 64, 0,
                List.of(row(8, "minecraft:ice"), row(1, "minecraft:ice"), row(2, "minecraft:glass"), row(3, null)));
        state.accept(read);
        assertEquals(List.of(1, 8), state.encasedItems().stream().map(EncasedItem::id).toList());
        assertEquals(new EncasedItem(1, "White Gift", new Vec3(1, 64, 0), "minecraft:ice"), state.encasedItems().getFirst());
        assertTrue(state.nearby().isEmpty());
        ice.close();
        ice.close();
        assertTrue(state.watchedEncased().isEmpty());
        assertTrue(state.encasedItems().isEmpty());
        state.watchEncased(Set.of("minecraft:ice"));
        state.encasedItemsAvailable(false);
        state.accept(read);
        assertTrue(state.encasedItems().isEmpty());
        need.close();
    }
}
