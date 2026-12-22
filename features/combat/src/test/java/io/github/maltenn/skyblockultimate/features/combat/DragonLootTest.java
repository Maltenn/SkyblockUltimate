package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.List;

class DragonLootTest {
    @Test void phasesAndKinds() {
        for (var k : DragonKind.values()) {
            if (k == DragonKind.UNKNOWN) continue;
            for (String suffix : List.of("_FRAGMENT", "_DRAGON_BOOTS", "_DRAGON_HELMET", "_DRAGON_LEGGINGS", "_DRAGON_CHESTPLATE")) {
                assertNotNull(DragonLoot.lookup(k + suffix, k, true, false));
                assertNull(DragonLoot.lookup(k + suffix, k, false, false));
            }
        }
        for (String id : List.of("DRAGON_CLAW","ENDER_DRAGON;3","ENDER_DRAGON;4","DYE_PEARLESCENT","ASPECT_OF_THE_DRAGON"))
            assertNotNull(DragonLoot.lookup(id, DragonKind.OLD, true, false));
        for (String id : List.of("REMNANT_OF_THE_EYE","CRYSTAL_FRAGMENT"))
            assertTrue(DragonLoot.lookup(id, DragonKind.OLD, false, false).fight());
        for (String id : List.of("HOLY_FRAGMENT","WISE_FRAGMENT","DRAGON_HORN","DRAGON_SCALE","ENDER_STONE","SUMMONING_EYE"))
            assertNull(DragonLoot.lookup(id, DragonKind.OLD, true, false));
        for (String id : List.of("ENDER_PEARL","ENCHANTED_ENDER_PEARL")) {
            assertNull(DragonLoot.lookup(id, DragonKind.OLD, true, true));
            assertNotNull(DragonLoot.lookup(id, DragonKind.OLD, true, false));
        }
    }
}
