package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.features.combat.MinibossRoster.Quest;
import io.github.maltenn.skyblockultimate.features.combat.MinibossRoster.SlayerKind;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MinibossRosterTest {
    @Test
    void parsesOnlyKnownBossesAndCanonicalTiers() {
        var bosses = Map.of("Revenant Horror", SlayerKind.REVENANT, "Tarantula Broodfather", SlayerKind.TARANTULA,
                "Sven Packmaster", SlayerKind.SVEN, "Voidgloom Seraph", SlayerKind.VOIDGLOOM,
                "Inferno Demonlord", SlayerKind.INFERNO, "Riftstalker Bloodfiend", SlayerKind.RIFTSTALKER);
        var tiers = List.of("I", "II", "III", "IV", "V");
        bosses.forEach((name, kind) -> {
            for (int i = 0; i < tiers.size(); i++) {
                assertEquals(new Quest(kind, i + 1), MinibossRoster.quest(name + " " + tiers.get(i)).orElseThrow());
            }
        });
        for (String bad : List.of("", "garbage", "Fake IV", "Sven Packmaster", "Revenant Horror IIII",
                "Voidgloom Seraph VI", "Inferno Demonlord 3")) {
            assertTrue(MinibossRoster.quest(bad).isEmpty());
        }
    }

    @Test
    void eachTierAddsOnlyItsOwnKindsNames() {
        var all = new HashSet<String>();
        check(all, SlayerKind.REVENANT, "Revenant Sycophant", "Revenant Champion", "Deformed Revenant",
                "Atoned Champion", "Atoned Revenant");
        check(all, SlayerKind.TARANTULA, "Tarantula Vermin", "Tarantula Beast", "Mutant Tarantula",
                "Primordial Jockey", "Primordial Viscount");
        // Skyblocker lists the souls of tier V from tier IV on: one miss costs more than one name too many.
        var sven = Set.of("Pack Enforcer", "Sven Follower", "Sven Alpha", "Follower Soul", "Primal Soul");
        assertEquals(Set.of("Pack Enforcer"), MinibossRoster.names(SlayerKind.SVEN, 3));
        for (int tier = 4; tier <= 5; tier++) assertEquals(sven, MinibossRoster.names(SlayerKind.SVEN, tier));
        all.addAll(sven);
        check(all, SlayerKind.VOIDGLOOM, "Voidling Devotee", "Voidling Radical", "Voidcrazed Maniac");
        check(all, SlayerKind.INFERNO, "Flare Demon", "Kindleheart Demon", "Burningsoul Demon");
        check(all, SlayerKind.RIFTSTALKER);
        assertEquals(all, SlayerMinibosses.NAMES);
        var quest = new Quest(SlayerKind.VOIDGLOOM, 4);
        assertTrue(MinibossRoster.isMiniboss("  voidCRAZED maniac ", quest));
        assertFalse(MinibossRoster.isMiniboss("Voidcrazed Maniac II", quest));
        assertFalse(MinibossRoster.isMiniboss("Revenant Champion", quest));
    }

    private static void check(Set<String> all, SlayerKind kind, String... names) {
        for (int tier = 1; tier <= 5; tier++) {
            int size = Math.min(names.length, Math.max(0, 2 * tier - 5));
            assertEquals(Set.copyOf(List.of(names).subList(0, size)), MinibossRoster.names(kind, tier));
        }
        all.addAll(List.of(names));
    }
}
