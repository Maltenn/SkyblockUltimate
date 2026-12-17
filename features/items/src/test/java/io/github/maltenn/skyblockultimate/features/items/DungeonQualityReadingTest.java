package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.features.items.DungeonQualityReading.Quality;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class DungeonQualityReadingTest {
    private static Optional<Quality> read(String json) {
        return DungeonQualityReading.read(ItemReader.read(ItemReader.parseJson(json), "Drop", List.of(), 1).orElseThrow());
    }

    @Test
    void readsNumericFieldsIndependently() {
        assertEquals(new Quality(42, OptionalInt.of(7), false, 0), read("""
                {"id":"SHADOW_FURY","baseStatBoostPercentage":42,"item_tier":7}
                """).orElseThrow());
        assertEquals(new Quality(42, OptionalInt.empty(), true, 6), read("""
                {"id":"DROP","baseStatBoostPercentage":42.0,"is_shiny":1,"dungeon_item_level":6}
                """).orElseThrow());
        assertEquals(new Quality(0, OptionalInt.empty(), false, 0), read("""
                {"id":"DROP","baseStatBoostPercentage":0,"item_tier":"7","is_shiny":"1"}
                """).orElseThrow());
        var item = ItemReader.read(Map.of("id", "DROP", "baseStatBoostPercentage", (byte) 50, "item_tier", 8),
                "Drop", List.of(), 1).orElseThrow();
        assertTrue(DungeonQualityReading.read(item).orElseThrow().max());
    }

    @Test
    void skipsAbsentRollsStringsAndPets() {
        assertTrue(read("""
                {"id":"DROP","item_tier":7}
                """).isEmpty());
        assertTrue(read("""
                {"id":"DROP","baseStatBoostPercentage":"42"}
                """).isEmpty());
        assertTrue(read("""
                {"id":"PET","petInfo":{"type":"BINGO","tier":"EPIC","exp":62},"baseStatBoostPercentage":42}
                """).isEmpty());
    }

    @Test
    void namesOnlyKnownBands() {
        List<String> bands = List.of("Entrance", "F1", "F2", "F3", "F4/M1", "F5/M2", "F6/M3", "F7/M4", "M5", "M6", "M7");
        for (int tier = 0; tier < bands.size(); tier++) {
            assertEquals(Optional.of(bands.get(tier)), DungeonQualityReading.floors(tier));
        }
        assertTrue(DungeonQualityReading.floors(11).isEmpty());
        assertTrue(DungeonQualityReading.floors(-1).isEmpty());
    }
}
