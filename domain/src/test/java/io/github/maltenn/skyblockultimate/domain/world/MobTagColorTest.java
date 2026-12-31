package io.github.maltenn.skyblockultimate.domain.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class MobTagColorTest {
    private final MobState state;

    MobTagColorTest() {
        var catalog = new PatternCatalog();
        MobReader.register(catalog);
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        state = new MobState(new MobReader(catalog),
                new SimpleEventBus(thread, (a, b, e) -> { throw new AssertionError(e); }));
        state.need();
    }

    private void read(SeenEntity... rows) {
        state.accept(new Facts.Entities("Me", 0, 64, 0, List.of(rows)));
    }

    private SeenEntity tag(String color) {
        return new SeenEntity(2, SeenEntity.NAME_TAG, "Livid 7M❤", 0, 67, 0, 0, 0, color, 1L);
    }

    @Test
    void bodyIdAndLatestReadOnly() {
        var body = new SeenEntity(1, SeenEntity.PLAYER, null, 0, 64, 0, .6, 2);
        read(body, tag("color:ff5555"));
        assertEquals(0xff5555, state.tagColor(1).orElseThrow());
        assertTrue(state.tagColor(2).isEmpty());
        read(body, tag(null));
        assertTrue(state.tagColor(1).isEmpty());
        for (String bad : List.of("color:gg1111", "color:fff", "other:ff5555")) {
            read(body, tag(bad));
            assertTrue(state.tagColor(1).isEmpty());
        }
    }

    @Test
    void whatFloatsOverTheNameHasNoSay() {
        var body = new SeenEntity(1, SeenEntity.MOB, null, 0, 64, 0, .6, 2);
        for (String above : List.of("BOSS", "MINIBOSS", "You will regret this!")) {
            read(body, tag("color:aa00aa"),
                    new SeenEntity(3, SeenEntity.NAME_TAG, above, 0, 67.3, 0, 0, 0, "color:ff5555", 1L));
            assertEquals(0xaa00aa, state.tagColor(1).orElseThrow(), above);
        }
    }

    @Test
    void looseStackUsesHighestTag() {
        read(new SeenEntity(3, SeenEntity.NAME_TAG, "Timer", 0, 66, 0, 0, 0, "color:ffffff", null),
                tag("color:0000aa"));
        assertEquals(0xaa, state.tagColor(2).orElseThrow());
        state.clear();
        assertTrue(state.tagColor(2).isEmpty());
        state.tagColorsAvailable(false);
        assertFalse(state.tagColorsAvailable());
    }
}
