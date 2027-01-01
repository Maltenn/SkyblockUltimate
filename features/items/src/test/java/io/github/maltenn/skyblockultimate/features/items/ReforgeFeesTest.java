package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.Part;
import io.github.maltenn.skyblockultimate.api.estimate.ReforgeFees;
import io.github.maltenn.skyblockultimate.api.estimate.UpgradeParts;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class ReforgeFeesTest {
    @Test
    void bundledTableReadsAndCoversEveryStoneReforgeWeRank() {
        var fees = ReforgeFees.load();
        assertEquals(0, fees.skipped());
        for (var row : ReforgeTable.all()) {
            if (row.stone().isEmpty()) {
                assertTrue(row.applyCost().isEmpty());
                continue;
            }
            assertTrue(fees.reforge(row.name()).isPresent(), row.name());
            assertEquals(row.stats().keySet(), row.applyCost().keySet());
        }
    }

    /** Item data calls Hyper "warped" and Warped "aote_stone" (NEU reforgestones.json, nbtModifier). */
    @Test
    void itemDataNamesAreNotTheShownNames() {
        var prices = new FixedPrices().lowestBin("ENDSTONE_GEODE", 1000).lowestBin("AOTE_STONE", 9_000_000);
        var hyper = UpgradeParts.of(ReforgeAdviceTest.item("SWORD", "warped", "LEGENDARY SWORD"), prices);
        assertEquals(List.of("Hyper (End Stone Geode)", "100k to apply"), hyper.parts().stream().map(Part::label).toList());
        assertEquals(101_000, hyper.coins("reforge"));
        var warped = UpgradeParts.of(ReforgeAdviceTest.item("ASPECT_OF_THE_END", "aote_stone", "RARE SWORD"), prices);
        assertEquals(9_250_000, warped.coins("reforge"));
        for (var name : Map.of("warped", "Hyper", "aote_stone", "Warped", "coldfusion", "Coldfused",
                "jerry_stone", "Jerry's", "blood_shot", "Bloodshot").entrySet()) {
            assertEquals(name.getValue(), ReforgeAdvice.current(ReforgeAdviceTest.item("S", name.getKey(), "RARE SWORD"))
                    .orElseThrow().name());
        }
    }

    @Test
    void feesPerRarityAndBadRows() {
        var fees = ReforgeFees.parse(List.of("a|b\tAlpha\tA_STONE\tA Stone\tEPIC=5,MYTHIC=9", "c\tC\tC_STONE\tC\tmany",
                "d\tD\tD_STONE\tD\tSHINY=1", "e\tE", "f\tF\tF_STONE\tF\t7"));
        assertEquals(3, fees.skipped());
        var alpha = fees.modifier("B").orElseThrow();
        assertEquals(alpha, fees.reforge("alpha").orElseThrow());
        assertEquals(OptionalLong.of(5), alpha.of(Rarity.EPIC));
        assertEquals(OptionalLong.empty(), alpha.of(Rarity.RARE));
        assertEquals(OptionalLong.of(9), alpha.of(Rarity.VERY_SPECIAL));
        assertEquals(OptionalLong.of(7), fees.modifier("f").orElseThrow().of(Rarity.DIVINE));
        // A fee for a rarity the table lacks is left out, not guessed.
        assertTrue(fees.modifier("z").isEmpty());
    }
}
