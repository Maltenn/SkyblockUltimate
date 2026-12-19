package io.github.maltenn.skyblockultimate.features.items;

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
        assertEquals(25, table.rows().size());
        var item = ItemReader.read(Map.of("id", "HOE", "farming_for_dummies", 2, "farming_for_dummies_count", 4),
                "Hoe", List.of(), 1).orElseThrow();
        for (var row : table.rows()) {
            assertTrue(List.of("mods", "scrolls", "power", "parts", "cosmetic", "accessory").contains(row.group()));
            assertTrue(List.of("count", "flag", "item_id", "item_ids", "map_item_ids", "rune", "template")
                    .contains(row.read()));
        }
        assertEquals(2, table.rows().get(1).value(item));
    }

    @Test
    void malformedRowsAreIsolated() {
        var table = UpgradeTable.parse(List.of("# note", "bad", "mods\tBook\tbook\tcount\tBook\t1",
                "mods\tBook\tbook\tcount\tBook\tbad", "mods\tBook\tbook\twhat\tBook\t0"));
        assertEquals(3, table.skipped());
        assertEquals(1, table.rows().size());
    }
}
