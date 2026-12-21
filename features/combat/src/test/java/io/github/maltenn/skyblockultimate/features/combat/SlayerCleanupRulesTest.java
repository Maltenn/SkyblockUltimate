package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.combat.SlayerCleanup.*;
import static io.github.maltenn.skyblockultimate.features.combat.SlayerCleanupRules.*;
import static io.github.maltenn.skyblockultimate.features.combat.SlayerLevels.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class SlayerCleanupRulesTest {
    @Test
    void exactGroupsAndDefaults() {
        for (var setting : List.of(ZOMBIE_SOUNDS, SPIDER_SOUNDS, WOLF_SOUNDS, ENDERMAN_SOUNDS, BLAZE_SOUNDS)) {
            assertEquals("keep", setting.defaultValue());
        }
        assertFalse(WITHER_DEDUPE.defaultValue());
        Map.of(ZOMBIE, 5, SPIDER, 12, WOLF, 8, ENDERMAN, 4, BLAZE, 8).forEach((line, size) -> {
            assertTrue(sounds(line, "", "keep", 2, false).isEmpty());
            var mute = sounds(line, "", "mute", 2, false);
            assertEquals(size, mute.size());
            var thin = sounds(line, "", "thin", 3, false);
            mute.forEach((id, gap) -> {
                assertTrue(id.startsWith("minecraft:"));
                assertEquals(0, gap);
                assertEquals(3000, thin.get(id));
                assertFalse(id.endsWith(".teleport"));
            });
        });
        assertEquals(Map.of("minecraft:entity.wither.spawn", 50), sounds(VAMPIRE, "rift", "keep", 2, true));
        assertTrue(sounds(VAMPIRE, "rift", "keep", 2, false).isEmpty());
        assertTrue(sounds(VAMPIRE, "hub", "mute", 2, true).isEmpty());
    }

    @Test
    void alertsAndWarningsSurvive() {
        Map<String, Integer> map = new HashMap<>();
        add(map, 0, "", "entity.wither.spawn", "entity.experience_orb.pickup", "block.note_block.harp",
                "entity.player.levelup", "entity.generic.explode", "entity.ender_dragon.growl");
        assertTrue(map.isEmpty());
        assertEquals(6, particles(BLAZE, true, true).size());
        assertFalse(particles(BLAZE, true, true).contains("minecraft:dust"));
        assertTrue(particles(BLAZE, true, false).isEmpty());
        assertTrue(particles(ENDERMAN, false, true).isEmpty());
    }
}
