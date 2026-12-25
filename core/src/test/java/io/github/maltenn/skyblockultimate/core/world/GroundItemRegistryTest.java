package io.github.maltenn.skyblockultimate.core.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.world.GroundItem;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class GroundItemRegistryTest {
    private GroundItemRegistry items;

    @BeforeEach
    void start() {
        var thread = new ClientThread();
        thread.bindToCurrentThread();
        items = new GroundItemRegistry(thread);
    }

    private static GroundItem drop(int id) {
        return new GroundItem(id, new SkyblockItem("ROTTEN_FLESH", Optional.empty(), "Rotten Flesh", List.of(), 1,
                Optional.empty(), "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(),
                Optional.empty(), Map.of()), new Vec3(id, 64, 0));
    }

    @Test
    void readsOnlyWhileSomebodyAsks() {
        assertFalse(items.wanted());
        items.update(List.of(drop(1)));
        assertTrue(items.current().isEmpty());
        var one = items.need();
        var two = items.need();
        items.update(List.of(drop(1)));
        var first = items.current();
        items.update(List.of(drop(1)));
        assertSame(first, items.current());
        one.close();
        one.close();
        assertTrue(items.wanted());
        assertEquals(1, items.current().size());
        two.close();
        assertFalse(items.wanted());
        assertTrue(items.current().isEmpty());
    }

    @Test
    void labelsOfAllFeaturesCountUntilTheyLetGo() {
        var one = items.label();
        var two = items.label();
        one.set(Set.of(1, 2));
        two.set(Set.of(2, 3));
        assertEquals(Set.of(1, 2, 3), items.labelled());
        var same = items.labelled();
        one.set(Set.of(2, 1));
        assertSame(same, items.labelled());
        one.close();
        one.set(Set.of(9));
        assertEquals(Set.of(2, 3), items.labelled());
        two.set(Set.of());
        assertTrue(items.labelled().isEmpty());
    }

    @Test
    void saysWhetherItCanRead() {
        assertFalse(items.available());
        items.report(true);
        assertTrue(items.available());
    }
}
