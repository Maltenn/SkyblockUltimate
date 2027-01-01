package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.Recipes;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import io.github.maltenn.skyblockultimate.features.items.MaterialWay.Kind;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.OptionalLong;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MaterialWaysTest {
    /** No recipe at all: shops are tested with the real ones in {@link MaterialPageTest}. */
    private static final Recipes NONE = (Recipes) Proxy.newProxyInstance(Recipes.class.getClassLoader(), new Class<?>[] {Recipes.class},
            (proxy, method, args) -> method.getReturnType() == List.class ? List.of() : null);

    private static List<MaterialWay> ways(String key, long units, boolean stranded, boolean compactor, Set<String> crafted, double pace) {
        var player = new MaterialWays.Player(stranded, OptionalDouble.empty(), currency -> OptionalLong.empty(), CraftedMinions.EMPTY, 24,
                compactor, PlayerProgress.NONE, counter -> 0, (mob, drop) -> 1, mob -> pace, mob -> 0, NpcStock.USUAL);
        return new MaterialWays(NONE, new FixedPrices(), ItemSources.bundled(), player)
                .of(key, units, crafted);
    }

    private static MaterialWay one(List<MaterialWay> ways, Kind kind) {
        return ways.stream().filter(way -> way.kind() == kind).findFirst().orElseThrow(() -> new AssertionError(ways.toString()));
    }

    @Test
    void aMinionCountsWhatItsStorageHolds() {
        // Cobblestone V: 384 in the storage, full long before the day is over.
        var plain = one(ways("COBBLESTONE", 3_840, false, false, Set.of(), 0), Kind.MINION);
        assertEquals(240, plain.hours(), 1e-6);
        assertEquals("Cobblestone Minion V", plain.name());
        // Compacted items help only where the list crafts them.
        assertEquals(240, one(ways("COBBLESTONE", 3_840, false, true, Set.of(), 0), Kind.MINION).hours(), 1e-6);
        assertTrue(one(ways("COBBLESTONE", 3_840, false, true, Set.of("ENCHANTED_COBBLESTONE"), 0), Kind.MINION).hours() < 100);
    }

    @Test
    void killsFollowChanceAndPace() {
        var mobs = ways("SUMMONING_EYE", 8, false, false, Set.of(), 100).stream().filter(way -> way.kind() == Kind.MOB).toList();
        assertFalse(mobs.isEmpty());
        for (var mob : mobs) if (mob.timed()) assertEquals(Math.ceil(8 / mob.yield()) / 100, mob.hours(), 1e-9);
        assertTrue(mobs.stream().anyMatch(mob -> mob.island().equals("the_end")), mobs.toString());
    }

    /** Shredded Sinew drops from Revenant Horror V alone, and that one asks for Zombie Slayer 7. */
    @Test
    void aSlayerTierThatIsNotOpenSaysSo() {
        var unknown = one(slayer(Map.of()), Kind.MOB);
        assertEquals("Revenant Horror V", unknown.name());
        assertTrue(unknown.facts().contains("Needs Zombie Slayer 7"), unknown.toString());
        assertTrue(unknown.open(), "nobody has seen the level");
        assertFalse(one(slayer(Map.of("Zombie", 3)), Kind.MOB).open());
        var open = one(slayer(Map.of("Zombie", 7)), Kind.MOB);
        assertTrue(open.open());
        assertEquals(unknown.facts().size() - 1, open.facts().size(), open.toString());
    }

    private static List<MaterialWay> slayer(Map<String, Integer> levels) {
        var player = new MaterialWays.Player(false, OptionalDouble.empty(), currency -> OptionalLong.empty(), CraftedMinions.EMPTY, 24,
                false, new PlayerProgress(Map.of(), Set.of(), levels), counter -> 0, (mob, drop) -> 1, mob -> 0, mob -> 0, NpcStock.USUAL);
        return new MaterialWays(NONE, new FixedPrices(), ItemSources.bundled(), player).of("SHARD_OF_THE_SHREDDED", 1, Set.of());
    }

    @Test
    void strandedPlayersAreSentNowhere() {
        for (String key : List.of("COAL", "DIAMOND", "WHEAT", "ENDER_PEARL", "RAW_FISH")) {
            for (var way : ways(key, 100, true, false, Set.of(), 0)) {
                assertTrue(Set.of("", MaterialWay.HOME, MaterialWay.GARDEN).contains(way.island()), way.toString());
            }
        }
        assertEquals("Villager", one(ways("SILKY_LICHEN", 1, true, false, Set.of(), 0), Kind.TRADE).name());
        assertTrue(ways("SILKY_LICHEN", 1, false, false, Set.of(), 0).isEmpty(), "only Stranded islands have villagers");
    }

    @Test
    void everyGatherRowNamesAnIslandWeKnow() {
        assertTrue(GatherPlaces.all().size() > 80);
        GatherPlaces.all().forEach((item, places) -> places.forEach(place -> {
            assertFalse(place.how().isBlank() || place.where().isBlank(), item);
            assertTrue(place.island().isEmpty() || MaterialWay.island(place.island()).isPresent(), item + " " + place.island());
            assertTrue(place.rate().isEmpty() || place.rate().matches("(?:garden|wood|gem):.+"), item);
        }));
    }
}
