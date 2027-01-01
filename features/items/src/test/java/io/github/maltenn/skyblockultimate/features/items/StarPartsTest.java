package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.EssenceCosts;
import io.github.maltenn.skyblockultimate.api.estimate.StarParts;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.core.item.CatalogItemUpgrades;
import io.github.maltenn.skyblockultimate.core.item.ItemCatalog;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class StarPartsTest {
    static ItemUpgrades catalog() throws Exception {
        try (var in = StarPartsTest.class.getResourceAsStream("/upgrades.json")) {
            var catalog = ItemCatalog.parse(in.readAllBytes());
            return new CatalogItemUpgrades(() -> catalog);
        }
    }

    @Test
    void splitMatchesInvestment() throws Exception {
        var upgrades = catalog();
        var prices = new FixedPrices().lowestBin("ESSENCE_WITHER", 1000).lowestBin("FIRST_MASTER_STAR", 4000)
                .lowestBin("SECOND_MASTER_STAR", 6000).lowestBin("ESSENCE_CRIMSON", 50)
                .lowestBin("KUUDRA_TEETH", 10).lowestBin("HEAVY_PEARL", 20);
        for (int stars : List.of(5, 7, 2)) {
            boolean crimson = stars == 2;
            String id = crimson ? "HOT_CRIMSON_CHESTPLATE" : "HYPERION";
            var item = ItemReader.read(Map.of("id", id, "upgrade_level", stars), id,
                    List.of(crimson ? "LEGENDARY CHESTPLATE" : "LEGENDARY DUNGEON SWORD"), 1).orElseThrow();
            var split = StarParts.of(item, upgrades, prices);
            assertEquals(EssenceCosts.invested(item, upgrades, prices).coins(),
                    split.normal().coins() + split.master().coins() + split.prestige().coins());
            assertEquals(Math.min(5, stars), split.normals());
            assertEquals(stars == 7 ? 10000 : 0, split.master().coins());
            assertEquals(crimson, split.prestige().coins() > 0);
            assertTrue(split.normal().coins() > 0);
        }
    }
}
