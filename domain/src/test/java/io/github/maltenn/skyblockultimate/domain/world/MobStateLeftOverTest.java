package io.github.maltenn.skyblockultimate.domain.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** A name tag outlives its body: first with the old health, then with none. */
class MobStateLeftOverTest {
    private static final SeenEntity BODY = new SeenEntity(1, SeenEntity.MOB, "", 3, 64, 0, 0.6, 1.95);
    private MobState state;

    @BeforeEach
    void start() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var catalog = new PatternCatalog();
        MobReader.register(catalog);
        state = new MobState(new MobReader(catalog), new SimpleEventBus(thread, (a, b, e) -> { throw new AssertionError(e); }));
        state.need();
    }

    private static SeenEntity tag(double x, String health) {
        return new SeenEntity(101, SeenEntity.NAME_TAG, "[Lv750] Minos Inquisitor " + health + "/40M❤", x, 66, 0, .5, .5);
    }

    private boolean leftOver(SeenEntity... seen) {
        state.accept(new Facts.Entities("Me", 0, 64, 0, List.of(seen)));
        return state.leftOver(state.nearby().getFirst());
    }

    @Test
    void aTagWhereItsBodyJustWas() {
        assertFalse(leftOver(BODY, tag(3, "40M")));
        assertTrue(leftOver(tag(3, "40M")));
        assertTrue(leftOver(tag(3, "0")));
    }

    @Test
    void aTagElsewhereOrLongAfterIsAMob() {
        assertFalse(leftOver(tag(3, "40M")), "a mob can load with its tag first");
        assertFalse(leftOver(BODY, tag(3, "40M")));
        assertFalse(leftOver(tag(20, "40M")));
        for (int i = 0; i < 12; i++) state.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
        assertFalse(leftOver(tag(3, "40M")));
    }
}
