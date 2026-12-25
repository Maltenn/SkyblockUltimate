package io.github.maltenn.skyblockultimate.domain.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.SimpleEventBus;
import io.github.maltenn.skyblockultimate.domain.fact.FactCodec;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.TimedFact;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class MobStateHeadNamesTest {
    private static final String SKIN = "texture:" + "ab".repeat(32);

    @Test
    void namesAreReadOnlyWhileWatchedAndNeverCountAsAMob() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        var catalog = new PatternCatalog();
        MobReader.register(catalog);
        var mobs = new MobState(new MobReader(catalog),
                new SimpleEventBus(thread, (a, b, e) -> { throw new AssertionError(e); }));
        var read = new Facts.Entities("Me", 0, 70, 0, List.of(
                new SeenEntity(7, SeenEntity.HEAD, SKIN, 2, 73, 0, .5, 1.9, null, null),
                new SeenEntity(7, SeenEntity.HEAD_NAME, "Ashwreath", 2, 73, 0, 0, 0)));
        var timed = new TimedFact(3, read);
        assertEquals(timed, FactCodec.decode(FactCodec.encode(timed)));
        var need = mobs.need();
        mobs.accept(read);
        assertFalse(mobs.headNamesWatched());
        assertEquals(Optional.empty(), mobs.headName(7), "nobody asked");

        var one = mobs.watchHeadNames();
        var two = mobs.watchHeadNames();
        mobs.accept(read);
        assertEquals(1, mobs.heads().size(), "the name is not a second head");
        assertEquals(Optional.of("Ashwreath"), mobs.headName(7));
        assertEquals(Optional.empty(), mobs.headName(8));
        one.close();
        one.close();
        assertTrue(mobs.headNamesWatched(), "the other reader still wants them");

        mobs.accept(new Facts.Entities("Me", 0, 70, 0, List.of()));
        assertEquals(Optional.empty(), mobs.headName(7), "gone with its stand");
        mobs.accept(read);
        two.close();
        assertFalse(mobs.headNamesWatched());
        assertEquals(Optional.empty(), mobs.headName(7));
        need.close();
    }
}
