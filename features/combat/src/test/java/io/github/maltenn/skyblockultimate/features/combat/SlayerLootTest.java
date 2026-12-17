package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SlayerLootTest {
    @Test
    void familiesAndLoot() {
        var bosses = List.of("Revenant Horror I", "Tarantula Broodfather II", "SVEN PACKMASTER III",
                "Voidgloom Seraph IV", "Inferno Demonlord IV", "Riftstalker Bloodfiend V");
        var tokens = List.of("Revenant Flesh", "Tarantula Web", "Wolf Tooth", "Null Sphere",
                "Derelict Ashe", "Covenant Seal");
        var common = List.of("Foul Flesh", "Toxic Arrow Poison", "Hamster Wheel", "Twilight Arrow Poison",
                "Enchanted Blaze Powder", "Bubba Blister");
        for (int i = 0; i < bosses.size(); i++) {
            String family = SlayerLoot.family(bosses.get(i)).orElseThrow();
            assertEquals(bosses.get(i).split(" ")[0].toLowerCase(java.util.Locale.ROOT), family);
            assertEquals(List.of(1, 2, 3, 4, 4, 5).get(i), SlayerLoot.tier(bosses.get(i)));
            assertTrue(SlayerLoot.counts(family, tokens.get(i), Set.of()));
            assertTrue(SlayerLoot.counts(family, common.get(i), Set.of()));
            assertTrue(SlayerLoot.counts(family, "New", Set.of("New")));
            assertFalse(SlayerLoot.counts(family, "Rotten Flesh", Set.of()));
        }
        assertTrue(SlayerLoot.family("Revenant Imposter IV").isEmpty());
        assertTrue(SlayerLoot.family("").isEmpty());
        assertEquals(0, SlayerLoot.tier("Sven Packmaster IX"));
        assertEquals(0, SlayerLoot.tier(""));
    }
}
