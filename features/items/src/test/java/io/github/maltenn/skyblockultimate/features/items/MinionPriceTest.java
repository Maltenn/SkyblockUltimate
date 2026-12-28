package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import io.github.maltenn.skyblockultimate.features.items.MinionPrice.Market;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import org.junit.jupiter.api.Test;

class MinionPriceTest {
    private final FixedPrices prices = new FixedPrices();

    @Test
    void aRawCropOrLogCountsAsItsEnchantedItem() {
        prices.bazaar("CARROT_ITEM", 9, .4).bazaar("ENCHANTED_CARROT", 800, 640).npc("CARROT_ITEM", 3)
                .bazaar("LOG", 34, 1).bazaar("ENCHANTED_OAK_LOG", 1_600, 1_280).npc("LOG", 2);
        assertEquals(new MinionPrice(4, Market.BAZAAR), MinionPrice.of(prices, "CARROT_ITEM", false));
        assertEquals(new MinionPrice(8, Market.BAZAAR), MinionPrice.of(prices, "LOG", false));
        assertEquals(new MinionPrice(10, Market.BAZAAR), MinionPrice.of(prices, "LOG", true), "not the raw offer");
    }

    @Test
    void anNpcThatPaysMoreWins() {
        prices.bazaar("CARROT_ITEM", 9, .4).bazaar("ENCHANTED_CARROT", 400, 320).npc("CARROT_ITEM", 3);
        assertEquals(new MinionPrice(3, Market.NPC), MinionPrice.of(prices, "CARROT_ITEM", false));
        prices.bazaar("COBBLESTONE", 2, 1).npc("COBBLESTONE", 1);
        assertEquals(new MinionPrice(1, Market.BAZAAR), MinionPrice.of(prices, "COBBLESTONE", false));
    }

    @Test
    void withoutTheEnchantedOneTheRawPriceStands() {
        prices.bazaar("LOG", 34, 1);
        assertEquals(new MinionPrice(34, Market.BAZAAR), MinionPrice.of(prices, "LOG", true));
        prices.lowestBin("ODD", 500);
        assertEquals(new MinionPrice(500, Market.AUCTION), MinionPrice.of(prices, "ODD", false));
        assertNull(MinionPrice.of(prices, "UNKNOWN", false));
    }
}
