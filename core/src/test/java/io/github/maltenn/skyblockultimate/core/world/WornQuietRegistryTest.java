package io.github.maltenn.skyblockultimate.core.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Sounds.WornSource;
import io.github.maltenn.skyblockultimate.core.world.WornQuietRegistry.Wearer;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class WornQuietRegistryTest {
    private static final String NOTE = "minecraft:block.note_block.";
    private static final String HARP = NOTE + "harp";
    private static final String ITEM = "MUSIC_PANTS";
    private static final Set<String> IDS = Set.of(HARP, NOTE + "bass", NOTE + "basedrum", NOTE + "hat", NOTE + "snare");
    private final WornQuietRegistry rules = new WornQuietRegistry();

    private static Wearer at(double distance, boolean self) {
        return new Wearer(ITEM, -12.5, 0.5, 0.5 + distance, self);
    }

    private boolean blocked(Wearer... players) {
        return rules.blocks(HARP, -12.5, .5, .5, List.of(players));
    }

    @Test
    void checksEverySoundAtItsOwnPosition() {
        rules.add(new WornSource(IDS, ITEM, 5, true, false));
        var nearby = List.of(at(4.9, false));
        for (String id : IDS) {
            assertTrue(rules.wants(id));
            assertTrue(rules.blocks(id, -12.5, .5, .5, nearby));
        }
        for (String id : List.of(NOTE + "flute", "minecraft:block.glass.place")) {
            assertFalse(rules.wants(id));
            assertFalse(rules.blocks(id, -12.5, .5, .5, nearby));
        }
        assertFalse(rules.blocks(HARP, 27.5, .5, .5, nearby));
        assertFalse(rules.blocks(HARP, -12.51, .5, .5, nearby));
        assertFalse(rules.blocks(HARP, -12.5, .51, .5, nearby));
        assertFalse(rules.blocks(HARP, -12.5, .5, .49, nearby));
        assertTrue(rules.blocks(HARP, -12.5009, .5, .5, nearby));
        assertFalse(blocked(at(5.1, false)));
        assertFalse(blocked(new Wearer(ITEM, -9.5, 4.5, 1.5, false)));
        assertFalse(blocked(new Wearer("OTHER", -12.5, .5, .5, false)));
        assertEquals(6, rules.stopped(ITEM));
    }

    @Test
    void nearestBeforeOwnershipAndTiesPlay() {
        for (boolean self : List.of(true, false)) {
            for (boolean others : List.of(true, false)) {
                try (var _ = rules.add(new WornSource(IDS, ITEM, 5, others, self))) {
                    assertEquals(self, blocked(at(1, true), at(2, false)));
                    assertEquals(others, blocked(at(2, true), at(1, false)));
                    assertFalse(blocked(at(1, true), at(-1, false)));
                    assertEquals(others, blocked(at(1, true), at(-1, false), at(.5, false)));
                }
            }
        }
    }

    @Test
    void subscriptionsCloseIndependentlyAndCountsSurvive() {
        var first = rules.add(new WornSource(IDS, ITEM, 5, true, false));
        var second = rules.add(new WornSource(Set.of(HARP), ITEM, 5, true, true));
        assertTrue(blocked(at(5, false)));
        first.close();
        first.close();
        assertFalse(rules.wants(NOTE + "bass"));
        assertTrue(rules.wants(HARP));
        assertTrue(blocked(at(0, true)));
        second.close();
        assertFalse(rules.wants(HARP));
        assertFalse(blocked(at(0, true)));
        assertEquals(2, rules.stopped(ITEM));
        assertEquals(0, rules.stopped("OTHER"));
    }
}
