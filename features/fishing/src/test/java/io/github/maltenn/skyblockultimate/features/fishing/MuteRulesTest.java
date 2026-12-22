package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MuteRulesTest {
    private static Map<String, Integer> defaults(String island, String area, String pet) {
        return MuteRules.rules(island, area, pet, MuteRules.DEFAULT_ZONES, "mute", "mute", "thin", 3);
    }

    @Test
    void dragonNeedsIslandAndZone() {
        for (String island : Set.of("foraging_2", "galatea")) {
            for (String zone : Set.of(" Dragon's LAIR ", "Murkwater Depths")) {
                var rules = defaults(island, zone, "");
                assertEquals(6, rules.size());
                for (String sound : Set.of("ambient", "growl", "flap", "hurt", "death", "shoot")) {
                    assertEquals(0, rules.get("minecraft:entity.ender_dragon." + sound));
                }
            }
            assertTrue(defaults(island, "Village", "").isEmpty());
        }
        assertTrue(defaults("hub", "Dragon's Lair", "").isEmpty());
    }

    @Test
    void giftsOnlyInWorkshop() {
        for (String island : Set.of("winter", "jerrys_workshop")) {
            assertEquals(Map.of("minecraft:item.totem.use", 0), defaults(island, "", ""));
        }
        assertTrue(defaults("hub", "", "").isEmpty());
    }

    @Test
    void dolphinNeedsPetAndFishingIsland() {
        for (String island : Set.of("", "rift", "the_rift", "garden", "kuudra", "kuudras_hollow",
                "dungeon", "dungeon_hub", "combat_3", "the_end", "mineshaft", "glacite_mineshafts",
                "safari", "mining_1", "gold_mine", "golemforge")) {
            assertTrue(defaults(island, "", "Dolphin").isEmpty(), island);
        }
        assertTrue(defaults("fishing_1", "", "Squid").isEmpty());
        assertEquals(Map.of("minecraft:entity.parrot.ambient", 3000),
                defaults("fishing_1", "", "[Lvl 80] Dolphin"));
    }

    @Test
    void choicesAreIndependent() {
        assertEquals(Map.of("minecraft:item.totem.use", 60000, "minecraft:entity.parrot.ambient", 0),
                MuteRules.rules("winter", "", "Dolphin", "", "keep", "thin", "mute", 60));
        assertTrue(MuteRules.rules("winter", "", "Dolphin", "", "mute", "keep", "keep", 1).isEmpty());
    }
}
