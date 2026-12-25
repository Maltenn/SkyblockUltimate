package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.KuudraProfitPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.domain.text.*;
import org.junit.jupiter.api.Test;

class KuudraProfitPatternsTest {
    @Test
    void catalogue() {
        var catalog = new PatternCatalog();
        catalog.observed("Odin Vesuvius.kt", STAR_TOKEN);
        catalog.observed("Skyblocker ChestValue.java", BUTTON);
        catalog.observed("Skyblocker ChestValue.java and SkyHanni InstanceChestAPI.kt", CHEST_TITLE);
        catalog.observed("SkyHanni InstanceChestAPI.kt kuudrachest", CHEST_ICON);
        catalog.observed("SkyHanni InstanceChestAPI.kt runname and CroesusChestTracker.kt", RUN_TIER);
        catalog.observed("Skyblocker CroesusProfit.java", CONTENTS);
        catalog.observed("Odin Vesuvius.kt", COST);
        catalog.observed("Skyblocker ChestValue.java KUUDRA_KEYS", KEY);
        catalog.observed("SkyHanni InstanceChestProfit.kt croesuscost", FREE);
        catalog.observed("SkyHanni InstanceChestProfit.kt alreadyopened", OPENED);
        catalog.observed("Odin Vesuvius.kt", BLOCKED);
        catalog.observed("Odin Vesuvius.kt", CLICK);
        catalog.observed("SkyHanni InstanceChestProfit.kt essence and Skyblocker ChestValue.java", ESSENCE);
        catalog.observed("Skyblocker ChestValue.java and Odin Vesuvius.kt (shape only, no literal example)", TEETH);
        catalog.observed("Skyblocker ChestValue.java and Odin Vesuvius.kt (shape only, no literal example)", PEARL);
        catalog.observed("SkyHanni InstanceChestProfit.kt attributeshard and Odin Vesuvius.kt", SHARD);
        catalog.observed("SkyHanni InstanceChestProfit.kt fakeitemname", REROLL);
        catalog.observed("Skyblocker CroesusProfit.java", BOOK);
        catalog.observed("Skyblocker ChestValue.java and Odin KuudraTracker.kt", DROP);
        catalog.observed("Odin KuudraTracker.kt", CANNOT_AFFORD);
        catalog.observed("Odin Vesuvius.kt", RUN, FINISHED);
        catalog.observed("SkyHanni CroesusChestTracker.kt", REROLLED);
        catalog.observed("Skyblocker ChestValue.java", REROLL_BUTTON);
        assertEquals(ALL.size(), catalog.entries().size());
        for (var entry : catalog.entries()) {
            assertTrue(ALL.contains(entry.declared()));
            assertEquals(Confidence.OBSERVED, entry.confidence());
            for (String example : entry.declared().examples())
                assertTrue(catalog.compiled(entry.declared()).matcher(example).matches(), example);
        }
    }

    @Test
    void boundaries() {
        for (String title : new String[]{"Wood Chest", "Paid Chest Loot", "My Free Chest"}) {
            assertFalse(KuudraChest.matches(CHEST_TITLE, title));
            assertFalse(KuudraChest.matches(CHEST_ICON, title));
        }
        assertFalse(KuudraChest.matches(KEY, "Basic Kuudra Key"));
        assertFalse(KuudraChest.matches(KEY, "Kuudra Keys"));
        assertFalse(KuudraChest.matches(COST, "Cost: 5 Coins extra"));
        assertFalse(KuudraChest.matches(SHARD, "Reroll Shard"));
        assertTrue(KuudraChest.matches(SHARD, "Dragon's Breath Shard x1,000"));
        assertTrue(KuudraChest.matches(ESSENCE, "Crimson Essence x1,000"));
        for (var tier : KeyTier.values()) {
            var line = KEY.examples().get(tier.ordinal());
            assertSame(tier, KuudraChest.lore("Paid", null, java.util.List.of("Contents", "Cost", line)).key());
        }
    }
}
