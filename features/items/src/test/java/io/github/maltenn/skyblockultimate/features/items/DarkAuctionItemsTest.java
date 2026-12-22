package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.DarkAuctionItems.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import org.junit.jupiter.api.Test;

class DarkAuctionItemsTest {
    private final FixedPrices prices = new FixedPrices().name("ENDER_ARTIFACT", "Ender Artifact");

    @Test
    void keys() {
        assertEquals("ENCHANTMENT_PROTECTION_7", key("Protection VII Book", prices));
        assertEquals("ENCHANTMENT_LIFE_STEAL_4", key("Life Steal 4 Book", prices));
        assertEquals("ENDER_ARTIFACT", key("Ender Artifact", prices));
        assertNull(key("Unknown", prices));
    }

    @Test
    void sellThenAverageThenLowest() {
        String id = "ENDER_ARTIFACT";
        assertNull(value("Ender Artifact", id, prices));
        prices.lowestBin(id, 40);
        assertEquals(40L, value("Ender Artifact", id, prices));
        prices.averageBin(id, 50, 60);
        assertEquals(50L, value("Ender Artifact", id, prices));
        prices.bazaar(id, 80, 70);
        assertEquals(70L, value("Ender Artifact", id, prices));
        prices.valuation(Valuation.NPC);
        assertNull(value("Ender Artifact", id, prices));
    }

    @Test
    void noMisleadingValues() {
        prices.lowestBin("MIDAS_SWORD", 1).lowestBin("MIDAS_STAFF", 2).lowestBin("TURTLE;4", 3);
        assertNull(value("Midas' Sword", "MIDAS_SWORD", prices));
        assertNull(value("Midas Staff", "MIDAS_STAFF", prices));
        assertNull(value("Turtle", "TURTLE;4", prices));
    }
}
