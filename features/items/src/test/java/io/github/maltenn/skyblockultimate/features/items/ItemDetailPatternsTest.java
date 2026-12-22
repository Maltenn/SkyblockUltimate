package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import static io.github.maltenn.skyblockultimate.features.items.ItemDetailPatterns.*;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class ItemDetailPatternsTest {
    @Test
    void examplesAndUnrelatedLines() throws IllegalAccessException {
        var catalog = new PatternCatalog();
        catalog.observed("Live 2026-12-14 and 2026-12-17, SkyOcean DrillLoreModifier.kt", TANK, ENGINE);
        catalog.observed("Live 2026-12-14 and 2026-12-17", TANK_SIZE, TANK_COOLDOWN, ENGINE_STAT, MODULE_NONE, PART_HINT);
        catalog.observed("Live 2026-12-14 and 2026-12-17, SkyOcean PetCandy.kt", PET_CANDY, PET_MAX);
        catalog.observed("Skysoft data/item_list/items.json PREHISTORIC_EGG", EGG_STEP);
        catalog.observed("SkyOcean MidasPaidBreakdownModifier.kt (label only)", MIDAS_PAID);
        for (var field : ItemDetailPatterns.class.getDeclaredFields()) {
            if (field.getType() != TextPattern.class) continue;
            var pattern = (TextPattern) field.get(null);
            for (String example : pattern.examples()) assertTrue(catalog.compiled(pattern).matcher(example).matches());
            for (String bad : List.of("Fuel: 9,748/10k", "Increases fuel capacity with part", "Progress to Level 99: 23.3%")) {
                assertFalse(pattern.compiled().matcher(bad).matches());
            }
        }
        assertTrue(ItemDetailPatterns.ENGINE_STAT.compiled().matcher("+60 Mining Speed").matches());
        assertTrue(ItemDetailPatterns.ENGINE_STAT.compiled().matcher("+60⚡ Mining Speed").matches());
    }
}
