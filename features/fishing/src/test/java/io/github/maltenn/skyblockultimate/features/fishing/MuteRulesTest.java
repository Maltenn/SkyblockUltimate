package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Sounds.Exact;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MuteRulesTest {
    private static final Exact GIFT = new Exact(MuteRules.GIFTS, 0.5f, 0.5f, 0, Float.MAX_VALUE, 0);
    private static final Exact STUN = new Exact(MuteRules.DOLPHIN, 0, Float.MAX_VALUE, 1.5f, 2, 3000);

    private static Set<Exact> defaults(String island, String area, boolean stuns) {
        return MuteRules.rules(island, area, stuns, MuteRules.DEFAULT_ZONES, "mute", "mute", "thin", 3);
    }

    @Test
    void dragonNeedsIslandAndZone() {
        for (String island : Set.of("foraging_2", "galatea")) {
            for (String zone : Set.of(" Dragon's LAIR ", "Murkwater Depths")) {
                var rules = defaults(island, zone, false);
                assertEquals(Set.of(Exact.any(MuteRules.JADE, 0)), rules);
            }
            assertTrue(defaults(island, "Village", false).isEmpty());
        }
        assertEquals(6, MuteRules.JADE.size());
        assertTrue(defaults("hub", "Dragon's Lair", false).isEmpty());
    }

    @Test
    void giftsOnlyInWorkshopAtHalfVolume() {
        for (String island : Set.of("winter", "jerrys_workshop")) {
            assertEquals(Set.of(GIFT), defaults(island, "", false));
        }
        assertTrue(defaults("hub", "", false).isEmpty());
        assertTrue(GIFT.matches(0.5f, 1));
        assertFalse(GIFT.matches(1, 1), "a real totem stays audible");
    }

    @Test
    void stunNeedsFishingIslandAndPitch() {
        for (String island : Set.of("", "rift", "the_rift", "garden", "kuudra", "kuudras_hollow",
                "dungeon", "dungeon_hub", "combat_3", "the_end", "mineshaft", "glacite_mineshafts",
                "safari", "mining_1", "gold_mine", "golemforge")) {
            assertTrue(defaults(island, "", true).isEmpty(), island);
        }
        assertTrue(defaults("fishing_1", "", false).isEmpty());
        assertEquals(Set.of(STUN), defaults("fishing_1", "", true));
        assertTrue(STUN.matches(1, 1.5f) && STUN.matches(1, 2));
        assertFalse(STUN.matches(1, 1), "a parrot stays audible");
        assertTrue(MuteRules.dolphin("[Lvl 80] Dolphin"));
        assertFalse(MuteRules.dolphin("Squid"));
    }

    @Test
    void choicesAreIndependent() {
        assertEquals(Set.of(new Exact(MuteRules.GIFTS, 0.5f, 0.5f, 0, Float.MAX_VALUE, 60_000),
                        new Exact(MuteRules.DOLPHIN, 0, Float.MAX_VALUE, 1.5f, 2, 0)),
                MuteRules.rules("winter", "", true, "", "keep", "thin", "mute", 60));
        assertTrue(MuteRules.rules("winter", "", true, "", "mute", "keep", "keep", 1).isEmpty());
    }
}
