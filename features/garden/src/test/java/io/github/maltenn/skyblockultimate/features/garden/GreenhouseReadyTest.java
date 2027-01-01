package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.garden.GreenhousePlan.Spot;
import io.github.maltenn.skyblockultimate.features.garden.MutationTable.Mutation;
import java.util.*;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** The mod's own layouts against the recipes: every marked spot grows its mutation, and nothing else can. */
class GreenhouseReadyTest {
    private static final Set<String> BASE = Set.of("Wheat Seeds", "Carrot", "Potato", "Pumpkin Seeds", "Melon Seeds", "Sugar Cane",
            "Cocoa Beans", "Sunflower", "Moonflower", "Wild Rose", "Cactus", "Nether Wart", "Red Mushroom", "Brown Mushroom");
    /** The recipe table names the plant, the crop list what is put into the ground. */
    private static final Map<String, String> PLANTED = Map.of("WHEAT", "SEEDS", "PUMPKIN", "PUMPKIN_SEEDS", "MELON", "MELON_SEEDS",
            "FIRE", "FLINT_AND_STEEL");

    private static Optional<String> at(GreenhousePlan plan, int x, int z) {
        return plan.spots().stream().filter(s -> !s.grows() && s.covers(x, z)).map(s -> s.crop().item()).findFirst();
    }

    /** What fills the slots around a square. */
    private static Map<String, Long> around(GreenhousePlan plan, int x, int z, int size) {
        var found = new ArrayList<String>();
        for (int i = x - 1; i <= x + size; i++) {
            for (int j = z - 1; j <= z + size; j++) {
                if (i < x || i >= x + size || j < z || j >= z + size) at(plan, i, j).ifPresent(found::add);
            }
        }
        return found.stream().collect(Collectors.groupingBy(s -> s, Collectors.counting()));
    }

    private static boolean grows(Mutation mutation, Map<String, Long> around) {
        return !mutation.needs().isEmpty() && mutation.needs().stream()
                .allMatch(need -> around.getOrDefault(PLANTED.getOrDefault(need.id(), need.id()), 0L) >= need.slots());
    }

    /** Four Dead Plants grow a Witherbloom, and a Zombud needs them too: no layout can keep those apart. */
    private static boolean partOf(Mutation other, Mutation wanted) {
        return !other.needs().isEmpty() && other.needs().stream().allMatch(n -> wanted.needs().stream()
                .anyMatch(w -> w.id().equals(n.id()) && w.slots() >= n.slots()));
    }

    @Test
    void everySpotGrowsItsMutationAndNoOther() {
        GreenhouseReady.ALL.forEach((id, plan) -> {
            var wanted = MutationTable.BUNDLED.byId().get(id);
            var spots = plan.spots().stream().filter(Spot::grows).toList();
            assertFalse(spots.isEmpty(), id);
            for (var spot : spots) {
                assertEquals(wanted.size(), spot.size(), id);
                assertTrue(grows(wanted, around(plan, spot.x(), spot.z(), spot.size())), id + " cannot grow at " + spot);
                for (var other : MutationTable.BUNDLED.byId().values()) {
                    if (other == wanted || other.size() > spot.size() || partOf(other, wanted)) continue;
                    for (int x = spot.x(); x <= spot.x() + spot.size() - other.size(); x++) {
                        for (int z = spot.z(); z <= spot.z() + spot.size() - other.size(); z++) {
                            assertFalse(grows(other, around(plan, x, z, other.size())), other.name() + " could take " + id + " at " + spot);
                        }
                    }
                }
            }
        });
    }

    @Test
    void everyMutationThatGrowsFromPlantsHasOneWithTheFullUniqueBonus() {
        assertEquals(MutationTable.BUNDLED.byId().values().stream().filter(m -> !m.needs().isEmpty()).map(Mutation::id).toList(),
                List.copyOf(GreenhouseReady.ALL.keySet()));
        GreenhouseReady.ALL.forEach((id, plan) -> assertTrue(plan.plants().keySet().stream().map(GreenhouseCrop::name)
                .filter(BASE::contains).count() >= 10, id));
    }

    @Test
    void aPumpkinOrGloomgourdPassesItsBonusRollToEverySpot() {
        for (var pair : Map.of("GLOOMGOURD", "PUMPKIN_SEEDS", "SOGGYBUD", "GLOOMGOURD").entrySet()) {
            var plan = GreenhouseReady.ALL.get(pair.getKey());
            for (var s : plan.spots()) {
                if (!s.grows()) continue;
                assertTrue(java.util.stream.Stream.of(at(plan, s.x() - 1, s.z()), at(plan, s.x() + 1, s.z()), at(plan, s.x(), s.z() - 1),
                        at(plan, s.x(), s.z() + 1)).anyMatch(Optional.of(pair.getValue())::equals), s.toString());
            }
        }
    }

    @Test
    void survivesSavingAndTurning() {
        GreenhouseReady.ALL.forEach((id, plan) -> {
            assertEquals(Optional.of(plan), GreenhousePlan.load(plan.save()), id);
            assertEquals(plan.plants(), plan.left().mirror().plants(), id);
        });
    }
}
