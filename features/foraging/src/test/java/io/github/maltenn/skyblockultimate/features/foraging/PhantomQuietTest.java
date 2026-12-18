package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.foraging.PhantomQuiet.Group;
import io.github.maltenn.skyblockultimate.features.foraging.PhantomQuiet.Mode;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PhantomQuietTest {
    @Test
    void sixDistinctVanillaSounds() {
        String prefix = "minecraft:entity.phantom.";
        assertEquals(Set.of(prefix + "flap"), Group.FLAPS.ids);
        assertEquals(Set.of(prefix + "ambient", prefix + "swoop"), Group.CRIES.ids);
        assertEquals(Set.of(prefix + "bite", prefix + "hurt", prefix + "death"), Group.HITS.ids);
        assertEquals(6, PhantomQuiet.ALL_IDS.size());
    }

    @Test
    void modesAndDefaults() {
        for (Group group : Group.values()) {
            assertTrue(PhantomQuiet.rules(Map.of(group, group.parse("keep")), 10).isEmpty());
            var thin = PhantomQuiet.rules(Map.of(group, group.parse("thin")), 10);
            var mute = PhantomQuiet.rules(Map.of(group, group.parse("mute")), 10);
            assertEquals(group.ids, thin.keySet());
            assertEquals(group.ids, mute.keySet());
            group.ids.forEach(id -> {
                assertEquals(10000, thin.get(id));
                assertEquals(0, mute.get(id));
            });
        }
        assertEquals(Mode.MUTE, Group.FLAPS.parse("?"));
        assertEquals(Mode.THIN, Group.CRIES.parse("?"));
        assertEquals(Mode.KEEP, Group.HITS.parse("?"));
        assertTrue(PhantomQuiet.rules(Map.of(Group.FLAPS, Mode.KEEP, Group.CRIES, Mode.KEEP,
                Group.HITS, Mode.KEEP), 4).isEmpty());
    }

    @Test
    void places() {
        for (String island : Set.of("galatea", "foraging_2")) {
            assertTrue(PhantomQuiet.placeOn(island, true, false));
            assertFalse(PhantomQuiet.placeOn(island, false, true));
        }
        assertTrue(PhantomQuiet.placeOn("safari", false, true));
        assertFalse(PhantomQuiet.placeOn("safari", true, false));
        for (String island : Set.of("hub", "foraging_3", "torrhus_canyon")) {
            assertFalse(PhantomQuiet.placeOn(island, true, true));
        }
    }
}
