package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import java.util.*;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;

class ReforgeAdviceTest {
    static SkyblockItem item(String id, String modifier, String tier) {
        return ItemReader.read(Map.of("id", id, "modifier", modifier, "uuid", id),
                "Sword", List.of("This item can be reforged!", tier), 1).orElseThrow();
    }

    static SkyblockItem sword(String modifier) {
        return ItemReader.read(Map.of("id", "SWORD", "modifier", modifier, "uuid", "SWORD"), "Sword",
                List.of("Strength: +100", "This item can be reforged!", "LEGENDARY SWORD"), 1).orElseThrow();
    }

    static SkyblockItem pet() {
        return ItemReader.read(Map.of("id", "PET", "petInfo", Map.of("type", "CAT", "tier", "RARE")),
                "Cat", List.of("RARE SWORD"), 1).orElseThrow();
    }

    private final FixedPrices prices = new FixedPrices().name("CLAW", "Dragon Claw")
            .bazaar("CLAW", 1200000, 1).lowestBin("CLAW", 42);

    @Test void slayerSwordsTakeWhatSwordsTake() {
        var katana = item("ATOMSPLIT_KATANA", "gentle", "LEGENDARY SLAYER SWORD");
        assertEquals("Withered", ReforgeAdvice.rank(katana, "damage", prices, false, false).getFirst().reforge().name());
    }

    @Test void ranking() {
        var item = sword("gentle");
        var options = ReforgeAdvice.rank(item, "damage", prices, false, false);
        assertEquals("Withered", options.getFirst().reforge().name());
        assertEquals(120, options.getFirst().gain());
        var fabled = options.stream().filter(o -> o.reforge().name().equals("Fabled")).findFirst().orElseThrow();
        assertEquals(1300000, fabled.cost().orElseThrow());
        assertEquals(85, fabled.gain());
        assertTrue(ReforgeAdvice.expectedRolls(item, fabled.reforge()).isEmpty());
        var basic = ReforgeAdvice.rank(item, "auto", prices, false, true);
        assertEquals(9, basic.size());
        assertEquals(9, ReforgeAdvice.expectedRolls(item, basic.getFirst().reforge()).orElseThrow());
        assertEquals("Spicy", basic.getFirst().reforge().name());
        assertEquals(135, ReforgeAdvice.rank(sword("unknown"), "auto", prices, false, false).getFirst().gain());
        assertEquals(0, ReforgeAdvice.rank(sword("withered"), "auto", prices, false, false).getFirst().gain());
        assertEquals(TooltipLine.GREEN, ReforgeCard.tooltip(ReforgeVerdict.of(sword("withered"), prices,
                OptionalLong.empty(), OptionalInt.empty()), ReforgeVerdictTest.source(prices), 0).getFirst().rgb());
    }

    @Test void restrictedStonesAndAutomaticFocus() {
        var rod = item("ROD", "", "RARE FISHING ROD");
        assertTrue(ReforgeTable.valid(rod).contains(ReforgeTable.byModifier("dirty").orElseThrow()));
        assertEquals("Pitchin'", ReforgeAdvice.rank(rod, "auto", prices, false, false).getFirst().reforge().name());
        var cold = ReforgeTable.byModifier("cold_fused").orElseThrow();
        assertFalse(ReforgeTable.valid(sword("")).contains(cold));
        assertTrue(ReforgeTable.valid(item("FIREDUST_DAGGER", "", "RARE SWORD")).contains(cold));
        var drill = item("DRILL", "", "DIVINE DRILL");
        assertEquals("Lustrous", ReforgeAdvice.rank(drill, "auto", prices, false, false).getFirst().reforge().name());
        assertEquals("ehp", ReforgeAdvice.focus(drill, "ehp"));
    }

    @Test void limitsAndTieBreaks() {
        var options = ReforgeAdvice.rank(sword(""), "auto", prices, OptionalLong.of(20));
        assertTrue(options.stream().anyMatch(o -> !o.allowed() && o.needs().contains("Mining 30 required")));
        var armor = item("A", "", "LEGENDARY BOOTS");
        prices.name("HORN", "Dragon Horn").lowestBin("HORN", 300);
        var tie = ReforgeAdvice.rank(armor, "damage", prices, true, false).stream()
                .filter(o -> o.score() == 20).toList();
        assertEquals("Renowned", tie.getFirst().reforge().name());
        assertEquals(250300, tie.getFirst().cost().orElseThrow());
        assertTrue(tie.getLast().cost().isEmpty());
        var divine = ReforgeAdvice.rank(item("X", "", "DIVINE SWORD"), "auto", prices, false, false);
        assertTrue(divine.getFirst().allowed(), "Divine has its own stats since 0.27.2");
        var gilded = ReforgeAdvice.rank(item("MIDAS_SWORD", "", "DIVINE SWORD"), "auto", prices, false, false).getLast();
        assertFalse(gilded.allowed());
        assertTrue(gilded.needs().contains("no stats at Divine"));
        var basic = ReforgeAdvice.rank(sword(""), "auto", prices, OptionalLong.of(4)).stream()
                .filter(o -> o.reforge().stone().isEmpty()).findFirst().orElseThrow();
        assertEquals(500, basic.cost().orElseThrow());
        assertFalse(basic.allowed());
        assertTrue(basic.needs().contains("Mining 5 required"), "even the Blacksmith since 0.28");
        for (var excluded : List.of(pet(), item("X", "", ""), item("A", "", "RARE ACCESSORY")))
            assertTrue(ReforgeAdvice.rank(excluded, "auto", prices, false, false).isEmpty());
    }

    @Test void defenseCountsForWhatItIsWorthToThePlayer() {
        var body = new ReforgeAdvice.Body(1000, 500);
        assertEquals(10 * 1000 / 600.0, body.worth(0, 10), 1e-9);
        assertEquals("For you 1 Defense is worth 1.7 Health", ReforgeCard.weighed(body));
        assertEquals(10, ReforgeAdvice.Body.UNKNOWN.worth(0, 10), 1e-9);
        assertTrue(ReforgeCard.weighed(ReforgeAdvice.Body.UNKNOWN).startsWith("Your stats are not known"));
        var chest = item("TEST_CHESTPLATE", "titanic", "LEGENDARY CHESTPLATE");
        // Much Health and little Defense wants Defense, and the other way round.
        var soft = best(chest, new ReforgeAdvice.Body(6000, 100));
        var hard = best(chest, new ReforgeAdvice.Body(500, 2000));
        assertTrue(soft.getOrDefault("defense", 0.0) > hard.getOrDefault("defense", 0.0), soft + " " + hard);
        assertTrue(soft.getOrDefault("health", 0.0) < hard.getOrDefault("health", 0.0), soft + " " + hard);
        // One stat alone stays as it was.
        assertEquals(ReforgeAdvice.rank(chest, "defense", prices, OptionalLong.empty(), OptionalInt.empty()),
                ReforgeAdvice.rank(chest, "defense", prices, OptionalLong.empty(), OptionalInt.empty(), body));
    }

    private java.util.Map<String, Double> best(SkyblockItem chest, ReforgeAdvice.Body body) {
        var best = ReforgeAdvice.rank(chest, "ehp", prices, OptionalLong.empty(), OptionalInt.empty(), body).getFirst().reforge();
        return ReforgeTable.stats(best, Rarity.LEGENDARY).orElseThrow();
    }
}
