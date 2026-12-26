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

class MobStateShownTest {
    private static SeenEntity row(int id, String item) {
        return new SeenEntity(id, SeenEntity.ITEM_DISPLAY, item, id, 64, 0, 0, 0);
    }

    @Test
    void onlyWatchedItemsNearestFirst() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var catalog = new PatternCatalog();
        MobReader.register(catalog);
        var events = new SimpleEventBus(thread, (a, b, e) -> { throw new AssertionError(e); });
        var state = new MobState(new MobReader(catalog), events);
        var need = state.need();
        var first = state.watchShown(Set.of("minecraft:string", "CRITTER_CAPSULE"));
        var second = state.watchShown(Set.of("minecraft:string"));
        var read = new Facts.Entities("Me", 0, 64, 0, List.of(row(8, "minecraft:string"),
                row(1, "minecraft:string"), row(2, "minecraft:stone"), row(3, "CRITTER_CAPSULE")));
        state.accept(read);
        assertEquals(List.of(1, 3, 8), state.shownItems().stream().map(ShownItem::id).toList());
        assertEquals(new Vec3(3, 64, 0), state.shownItems().get(1).position());
        first.close();
        first.close();
        assertEquals(Set.of("minecraft:string"), state.watchedShown());
        assertEquals(List.of(1, 8), state.shownItems().stream().map(ShownItem::id).toList());
        state.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
        assertTrue(state.shownItems().isEmpty());
        assertTrue(state.nearby().isEmpty());
        state.accept(read);
        state.shownItemsAvailable(false);
        assertTrue(state.shownItems().isEmpty());
        state.accept(read);
        assertTrue(state.shownItems().isEmpty());
        assertFalse(state.shownItemsAvailable());
        second.close();
        assertTrue(state.watchedShown().isEmpty());
        state.shownItemsAvailable(true);
        var paintings = state.watchShown(Set.of("minecraft:painting"));
        var painting = new SeenEntity(4, SeenEntity.ITEM_DISPLAY, "minecraft:painting", 4, 64, 0, 0, 0, 3L);
        state.accept(new Facts.Entities("Me", 0, 64, 0, List.of(row(1, "minecraft:string"), painting)));
        assertEquals(List.of(new ShownItem(4, "minecraft:painting", new Vec3(4, 64, 0), 3)), state.shownItems());
        paintings.close();
        assertTrue(state.shownItems().isEmpty());
        need.close();
    }

    @Test
    void flatTextsOnlyWhileWatched() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var catalog = new PatternCatalog();
        MobReader.register(catalog);
        var state = new MobState(new MobReader(catalog),
                new SimpleEventBus(thread, (a, b, e) -> { throw new AssertionError(e); }));
        var need = state.need();
        var read = new Facts.Entities("Me", 0, 64, 0, List.of(
                new SeenEntity(4, SeenEntity.ARROW, "text", 1, 64, 0, 0, 0, null, null, 0.0, 1.0)));
        state.accept(read);
        assertTrue(state.arrows().isEmpty());
        var watch = state.watchArrows();
        state.accept(read);
        assertEquals(List.of(new FloatingArrow(4, new Vec3(1, 64, 0), new Vec3(0, 0, 1))), state.arrows());
        watch.close();
        watch.close();
        assertTrue(state.arrows().isEmpty());
        assertFalse(state.arrowsWatched());
        need.close();
    }

    @Test
    void floatingTextsOnlyWhileWatched() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var catalog = new PatternCatalog();
        MobReader.register(catalog);
        var state = new MobState(new MobReader(catalog),
                new SimpleEventBus(thread, (a, b, e) -> { throw new AssertionError(e); }));
        var need = state.need();
        var read = new Facts.Entities("Me", 0, 64, 0, List.of(
                new SeenEntity(4, SeenEntity.TEXT, "Two\nlines", 1, 64, 0, 0, 0), new SeenEntity(5, SeenEntity.TEXT, " ", 1, 64, 0, 0, 0)));
        state.accept(read);
        assertTrue(state.texts().isEmpty());
        var watch = state.watchTexts();
        state.accept(read);
        assertEquals(List.of(new NameTag(4, "Two lines", new Vec3(1, 64, 0))), state.texts());
        assertTrue(state.nameTags().isEmpty() && state.nearby().isEmpty());
        watch.close();
        watch.close();
        assertTrue(state.texts().isEmpty());
        assertFalse(state.textsWatched());
        need.close();
    }
}
