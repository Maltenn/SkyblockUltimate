package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.ChestProfitPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class ChestProfitPatternsTest {
    @Test
    void observed() {
        var catalog = new PatternCatalog();
        catalog.observed("Odin Croesus.kt", CroesusLore.CATACOMBS);
        catalog.observed("Skyblocker CroesusProfit.java", CHEST_NAME);
        catalog.observed("Skyblocker ChestValue.java", CHEST_TITLE);
        catalog.observed("SkyOcean CroesusImpl.kt", COST_HEADER);
        catalog.observed("SkyHanni InstanceChestProfit.kt", KEY);
        catalog.observed("SkyHanni InstanceChestProfit.kt", NEEDS_KEY);
        catalog.observed("SkyHanni InstanceChestProfit.kt", OPENED);
        catalog.observed("Skyblocker CroesusProfit.java", BOOK);
        catalog.observed("Skyblocker ChestValue.java", SHARD);
        catalog.observed("Skyblocker CroesusProfit.java", PET);
        catalog.observed("Skyblocker ChestValue.java", OPEN_BUTTON);
        catalog.observed("SkyHanni CroesusChestTracker.kt", REROLL_BUTTON);
        catalog.observed("SkyHanni CroesusChestTracker.kt", REROLLED);
        catalog.observed("SkyHanni InstanceChestProfit.kt", REROLL_SHARD);
        catalog.observed("Skyblocker ChestValue.java", CroesusLore.DROP, CroesusLore.ESSENCE);
        catalog.observed("Skyblocker CroesusProfit.java", CroesusLore.CONTENTS, CroesusLore.COST);
        catalog.observed("SkyHanni InstanceChestProfit.kt", CroesusLore.FREE);
        for (var entry : catalog.entries()) {
            var pattern = entry.declared();
            for (var line : pattern.examples()) assertTrue(catalog.compiled(pattern).matcher(line).matches(), line);
        }
        for (var tier : TIERS) {
            for (var suffix : List.of("", " Chest")) {
                var title = catalog.compiled(CHEST_TITLE).matcher(tier + suffix);
                assertTrue(title.matches());
                assertEquals(tier, title.group("tier"));
            }
        }
        for (String bad : List.of("Iron", "Free Chest", "Reroll Shard", "Cost: 5 Coins extra", "")) {
            for (var pattern : ALL) {
                assertEquals(pattern == REROLL_SHARD && bad.equals("Reroll Shard"),
                        catalog.compiled(pattern).matcher(bad).matches());
            }
            assertFalse(catalog.compiled(CroesusLore.COST).matcher(bad).matches());
        }
    }
}
