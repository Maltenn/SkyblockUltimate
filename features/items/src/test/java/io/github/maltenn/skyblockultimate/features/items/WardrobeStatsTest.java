package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.SetBook.Kind.*;
import static io.github.maltenn.skyblockultimate.features.items.WardrobeFixtures.*;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class WardrobeStatsTest {
    @Test void signedOnlyAndPercentUnits() {
        var stats = WardrobeStats.parse(LORE);
        assertEquals(Map.of("Health", 320d, "Mining Speed", 290d, "Crit Chance%", 15d, "Sea Creature Chance%", 2.5), stats);
        assertEquals(-40, WardrobeStats.delta("Health", stats, Map.of("Health", 360d)));
        var book = new WardrobeBook();
        read(book, page(1, 3));
        assertEquals(1280d, WardrobeStats.sum(book.column(ARMOR, 0).pieces()).get("Health"));
    }

    @Test void tiesUseAlphabeticalOrder() {
        var stats = Map.of("Fishing Speed", 10d, "Mining Speed", 10d, "Speed", 20d, "Crit Damage%", 1d);
        assertEquals(List.of("Crit Damage%", "Speed", "Fishing Speed"), WardrobeStats.keys(stats, Map.of(), false));
        assertEquals(4, WardrobeStats.keys(stats, Map.of(), true).size());
    }
}
