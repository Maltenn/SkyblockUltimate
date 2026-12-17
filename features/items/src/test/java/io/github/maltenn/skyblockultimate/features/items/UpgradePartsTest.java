package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class UpgradePartsTest {
    private final FixedPrices prices = new FixedPrices().name("SIL_EX", "Silex").lowestBin("SIL_EX", 10)
            .name("POLAR", "Polarvoid Book").lowestBin("POLAR", 20).lowestBin("ENGINE", 30);

    private UpgradeParts.Result read(String type, String fields) {
        var item = ItemReader.read(ItemReader.parseJson("{\"id\":\"TEST\"," + fields + "}"),
                "Test", List.of("LEGENDARY " + type), 1).orElseThrow();
        return UpgradeParts.of(item, prices);
    }

    @Test
    void drillCapsAndTypes() {
        String fields = """
                "enchantments":{"efficiency":8},"polarvoid_count":"12","drill_part_engine":"engine",
                "drill_part_fuel_tank":"TANK","art_of_peace":true
                """;
        var drill = read("DRILL", fields);
        assertEquals(130, drill.coins("mods"));
        assertEquals(30, drill.coins("parts"));
        assertEquals(1, drill.unpriced());
        assertEquals(3, drill.parts().getFirst().count());
        assertTrue(read("SWORD", fields).parts().isEmpty());
        assertEquals(1, read("DUNGEON HELMET", fields).parts().size());
        assertEquals(50, read("PICKAXE", "\"enchantments\":{\"efficiency\":15}").coins());
    }

    @Test
    void flagsCountersListsAndMaps() {
        var sword = read("SWORD", """
                "ability_scroll":["A","a","B",false,"C","D"],"power_scroll":"POWER",
                "ethermerge":true,"transmission_tuner":6,"stats_book":[],"mana_disintegrator":"bad"
                """);
        assertEquals(List.of(4, 1, 1, 1, 1, 1, 1), sword.parts().stream().map(Part::count).toList());
        assertEquals(7, sword.unpriced());
        assertEquals(2, read("FISHING ROD", "\"rod_parts\":{\"hook\":\"A\",\"line\":\"B\"}").parts().size());
        prices.lowestBin("TALISMAN_ENRICHMENT_SPEED", 90);
        assertEquals(90, read("ACCESSORY", "\"talisman_enrichment\":\"speed\"").coins("accessory"));
    }

    @Test
    void cosmeticsAndPets() {
        prices.lowestBin("FIRE_RUNE;2", 400);
        var gear = read("HELMET", "\"runes\":{\"fire\":\"2\"},\"skin\":\"SKIN\"");
        assertEquals(400, gear.coins("cosmetic"));
        assertEquals(0, gear.coins());
        assertEquals(0, gear.unpriced());
        var pet = ItemReader.read(Map.of("id", "PET", "petInfo", "{\"type\":\"TIGER\",\"tier\":\"EPIC\"}",
                "skin", "SKIN", "stats_book", 1), "Pet", List.of(), 1).orElseThrow();
        assertTrue(pet.pet().isPresent());
        assertTrue(UpgradeParts.of(pet, prices).parts().isEmpty());
    }
}
