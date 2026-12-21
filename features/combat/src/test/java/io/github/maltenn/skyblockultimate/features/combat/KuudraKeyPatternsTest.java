package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.KuudraKeyPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class KuudraKeyPatternsTest {
    @Test
    void observedExamplesAndBoundaries() {
        var catalog = new PatternCatalog();
        catalog.observed("Skyblocker Kuudra.java", SHOP);
        catalog.observed("Skyblocker Kuudra.java ChestValue.java, SkyHanni InstanceChestProfit.kt", COINS);
        catalog.observed("SkyHanni LoreCostUtils.kt UtilsPatterns.kt", ITEM);
        catalog.observed("SkyHanni TabWidget.kt", HEADER);
        catalog.observed("SkyHanni CrimsonIsleReputationApi.kt", COUNT);
        for (var pattern : ALL) for (String example : pattern.examples())
            assertTrue(catalog.compiled(pattern).matcher(example).matches(), example);
        for (String bad : List.of("Mage Shop 2", "Rift Shop", "Barbarian"))
            assertFalse(SHOP.compiled().matcher(bad).matches());
        for (String bad : List.of("Coins", "12 Coins left")) assertFalse(COINS.compiled().matcher(bad).matches());
        assertFalse(HEADER.compiled().matcher("Reputation:").matches());
        assertNull(reputation(List.of("Honored", "19,130 / 20,000")));
        assertEquals(635L, reputation(List.of("Honored", " 635 ", "19,130")));
    }

    private String group(TextPattern pattern, String line, String name) {
        var match = pattern.compiled().matcher(line);
        assertTrue(match.matches(), line);
        return match.group(name);
    }

    @Test
    void captures() {
        assertEquals("Mage", group(SHOP, "Mage Shop", "faction"));
        assertEquals("Barbarian", group(HEADER, "Barbarian Reputation: extra", "faction"));
        for (String n : List.of("19,130", "635")) {
            assertEquals(n, group(COUNT, n, "rep"));
            assertEquals(n, group(COINS, n + " Coins", "coins"));
        }
        assertEquals("1.5", group(COINS, "1.5 Coin", "coins"));
        assertNull(group(ITEM, "Enchanted Pork", "amount"));
        assertEquals("Enchanted Pork", group(ITEM, "8x Enchanted Pork", "name"));
        assertEquals("8", group(ITEM, "8x Enchanted Pork", "amount"));
        for (String name : List.of("Enchanted Red Sand", "Enchanted Mycelium", "Nether Star")) {
            String amount = name.endsWith("Mycelium") ? "16" : "2";
            String line = name + " x" + amount;
            assertEquals(name, group(ITEM, line, "name"));
            assertEquals(amount, group(ITEM, line, "amount"));
        }
    }
}
