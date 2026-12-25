package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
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
        assertEquals(java.util.Map.of("strength", 90.0, "crit_damage", 65.0),
                ReforgeTable.stats(row, Rarity.DIVINE).orElseThrow());
        assertArrayEquals(new long[]{250,500,1000,2500,5000,10000,15000,25000,50000,0,0},
                Arrays.stream(Rarity.values()).mapToLong(ReforgeTable::rollCost).toArray());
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
        assertTrue(UpgradeAudit.missing(foil).contains("Reforge"));
    }
}
