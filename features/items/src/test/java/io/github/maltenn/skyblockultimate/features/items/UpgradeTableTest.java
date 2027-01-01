package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.UpgradeTable;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class UpgradeTableTest {
    @Test
    void shippedRowsAndAliases() {
        var table = UpgradeTable.load();
        assertEquals(0, table.skipped());
        assertEquals(29, table.rows().size());
        var item = ItemReader.read(Map.of("id", "HOE", "farming_for_dummies", 2, "farming_for_dummies_count", 4),
                "Hoe", List.of(), 1).orElseThrow();
        for (var row : table.rows()) {
            assertTrue(List.of("mods", "scrolls", "power", "parts", "cosmetic", "accessory").contains(row.group()));
            assertTrue(List.of("count", "flag", "item_id", "item_ids", "map_item_ids", "rune", "template", "booster_tiers")
                    .contains(row.read()));
        }
        assertEquals(2, table.rows().get(1).value(item));
    }

    /** Fields as SkyHanni's SkyBlockItemModifierUtils.kt reads them from live items. */
    @Test
    void fieldsTheGameWrites() {
        var labels = Map.of("artOfPeaceApplied", "Art of Peace", "bookworm_books", "Bookworm", "jalapeno_count", "Jalapeno",
                "wet_book_count", "Wet Book", "levelable_overclocks", "Overclocker", "sack_pss", "Pocket Sack-in-a-Sack",
                "polarvoid", "Polarvoid", "wood_singularity_count", "Wood Singularity");
        labels.forEach((field, label) -> {
            var row = UpgradeTable.load().rows().stream().filter(r -> r.label().equals(label)).findFirst().orElseThrow();
            String type = row.applies().isEmpty() ? "SWORD" : row.applies().getFirst();
            var item = ItemReader.read(Map.of("id", "GEAR", field, 1), "Gear", List.of("EPIC " + type), 1).orElseThrow();
            assertEquals(1, row.value(item), field);
        });
    }

    @Test
    void malformedRowsAreIsolated() {
        var table = UpgradeTable.parse(List.of("# note", "bad", "mods\tBook\tbook\tcount\tBook\t1",
                "mods\tBook\tbook\tcount\tBook\tbad", "mods\tBook\tbook\twhat\tBook\t0"));
        assertEquals(3, table.skipped());
        assertEquals(1, table.rows().size());
    }
}
