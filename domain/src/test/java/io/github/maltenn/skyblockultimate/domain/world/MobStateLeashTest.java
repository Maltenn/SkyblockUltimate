package io.github.maltenn.skyblockultimate.domain.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class MobStateLeashTest {
    private final MobState state;

    MobStateLeashTest() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var catalog = new PatternCatalog();
        MobReader.register(catalog);
        state = new MobState(new MobReader(catalog),
                new SimpleEventBus(thread, (a, b, e) -> { throw new AssertionError(e); }));
    }

    private void read(SeenEntity... rows) {
        state.accept(new Facts.Entities("Me", 0, 64, 0, List.of(rows)));
    }

    @Test
    void ownLeashAndBlankTags() {
        var need = state.need();
        var leash = new SeenEntity(9, SeenEntity.LEASH, "own", 5, 64, 0, 1, 2);
        read(leash, new SeenEntity(3, SeenEntity.NAME_TAG, "      ", 5, 66, 0, 1, 2),
                new SeenEntity(4, SeenEntity.NAME_TAG, "REEL", 6, 66, 0, 1, 2));
        assertEquals(List.of(new LeashEnd(9, new Vec3(5, 64, 0))), state.leashed());
        assertEquals(new Vec3(5, 66, 0), state.tagPosition(3).orElseThrow());
        assertEquals(new Vec3(6, 66, 0), state.tagPosition(4).orElseThrow());
        assertTrue(state.nameTags().stream().noneMatch(tag -> tag.id() == 3));
        assertTrue(state.nearby().stream().noneMatch(mob -> mob.id() == 9));
        read();
        assertTrue(state.leashed().isEmpty());
        assertTrue(state.tagPosition(3).isEmpty());
        read(leash);
        state.leashesAvailable(false);
        read(leash);
        assertTrue(state.leashed().isEmpty());
        state.leashesAvailable(true);
        read(leash);
        need.close();
        assertTrue(state.leashed().isEmpty());
    }
}
