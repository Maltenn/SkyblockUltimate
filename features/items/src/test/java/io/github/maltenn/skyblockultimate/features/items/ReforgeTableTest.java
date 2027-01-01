package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.UpgradeTable;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.*;
import org.junit.jupiter.api.Test;

class ReforgeTableTest {
    @Test void coverage() {
        var names = new HashSet<String>();
        for (var row : ReforgeTable.all()) {
            assertTrue(names.add(row.modifier()));
            assertFalse(row.stats().isEmpty());
            assertTrue(row.stats().keySet().containsAll(row.applyCost().keySet()));
        }
        assertFalse(names.isEmpty());
        for (String line : UpgradeTable.resource("reforge_stones.tsv")) {
            var fields = line.split("\t");
            for (String alias : fields[0].split("\\|"))
                assertEquals(Optional.of(fields[1]), ReforgeTable.byModifier(alias).orElseThrow().stone());
        }
    }

    @Test void tiers() {
        var row = ReforgeTable.byModifier("fabled").orElseThrow();
        for (var rarity : List.of(Rarity.SPECIAL, Rarity.VERY_SPECIAL))
            assertEquals(ReforgeTable.stats(row, Rarity.MYTHIC), ReforgeTable.stats(row, rarity));
        // Divine stats came with patch 0.27.2.
        assertEquals(Map.of("strength", 90.0, "crit_damage", 65.0), ReforgeTable.stats(row, Rarity.DIVINE).orElseThrow());
    }

    /** Patch 0.27.2: the fee follows the stone's rarity, a basic roll is flat (docs/game/guides/item-upgrades.md). */
    @Test void feesFollowTheStone() {
        assertEquals(500, ReforgeTable.ROLL_COST);
        for (var stone : Map.of("fabled", 100_000L, "withered", 250_000L, "bloodshot", 500_000L, "bustling", 5_000L).entrySet()) {
            var row = ReforgeTable.byModifier(stone.getKey()).orElseThrow();
            assertEquals(Set.of(stone.getValue()), Set.copyOf(row.applyCost().values()), stone.getKey());
        }
    }

    /** Patch 0.28: every reforge needs Mining 5, and the numbers of the guide's table. */
    @Test void currentNumbers() {
        for (var row : ReforgeTable.all()) assertTrue(row.mining() >= ReforgeTable.MINING, row.name());
        assertEquals(30, ReforgeTable.byModifier("jaded").orElseThrow().mining());
        assertEquals(23, ReforgeTable.byModifier("mossy").orElseThrow().mining());
        assertEquals(5, ReforgeTable.byModifier("fruitful").orElseThrow().mining());
        for (var name : List.of("renowned", "lucky")) assertFalse(ReforgeTable.stats(ReforgeTable.byModifier(name).orElseThrow(),
                Rarity.LEGENDARY).orElseThrow().containsKey("magic_find"), "lost in 0.27.3");
        assertEquals(Map.of("farming_fortune", 25.0), ReforgeTable.stats(ReforgeTable.byModifier("earthy").orElseThrow(),
                Rarity.LEGENDARY).orElseThrow());
        var rod = ReforgeTable.valid(ReforgeAdviceTest.item("ROD", "", "LEGENDARY FISHING ROD"));
        assertFalse(rod.contains(ReforgeTable.byModifier("fabled").orElseThrow()), "melee weapons only");
        assertTrue(rod.contains(ReforgeTable.byModifier("dirty").orElseThrow()));
    }

    @Test void categories() {
        var gauntlet = ItemReader.read(Map.of("id", "G"), "G", List.of("LEGENDARY DUNGEON GAUNTLET"), 1).orElseThrow();
        assertEquals(Set.of("sword", "pickaxe"), ReforgeTable.classes(gauntlet));
        var warped = ReforgeTable.byModifier("warped").orElseThrow();
        assertFalse(ReforgeTable.valid(gauntlet).contains(warped));
        assertTrue(ReforgeTable.valid(ReforgeAdviceTest.item("ASPECT_OF_THE_END", "", "RARE SWORD")).contains(warped));
    }

    @Test void slayerWeaponsAreWeapons() {
        var foil = ReforgeAdviceTest.item("SCORPION_FOIL", "", "EPIC SLAYER SWORD");
        assertEquals("SLAYER SWORD", foil.type());
        assertEquals(Set.of("sword"), ReforgeTable.classes(foil));
        assertFalse(ReforgeTable.valid(foil).isEmpty());
        assertTrue(MissingUpgrades.of(foil, MissingUpgrades.type(foil), new FixedPrices(), null).stream()
                .anyMatch(part -> part.label().equals("Reforge")));
    }
}
