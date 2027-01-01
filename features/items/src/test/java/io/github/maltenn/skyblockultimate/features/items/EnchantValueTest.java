package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.EnchantValue;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class EnchantValueTest {
    private final FixedPrices prices = new FixedPrices()
            .bazaar("ENCHANTMENT_SHARPNESS_3", 12, 10).lowestBin("ENCHANTMENT_SHARPNESS_1", 4)
            .lowestBin("ENCHANTMENT_CHAMPION_1", 80).lowestBin("ENCHANTMENT_CHAMPION_10", 500)
            .lowestBin("ENCHANTMENT_EFFICIENCY_8", 200);

    private EnchantValue.Priced price(String id, int level) {
        var item = ItemReader.read(Map.of("id", "TEST", "enchantments", Map.of(id, level)),
                "Test", List.of(), 1).orElseThrow();
        return EnchantValue.coins(item, prices);
    }

    @Test
    void exactStackingAndCombining() {
        assertEquals(12, price("sharpness", 3).coins());
        assertEquals(80, price("champion", 10).coins());
        assertEquals(24, price("sharpness", 4).coins());
        assertEquals(48, price("sharpness", 5).coins());
        prices.lowestBin("ENCHANTMENT_SHARPNESS_5", 60);
        assertEquals(60, price("sharpness", 5).coins());
        assertTrue(price("efficiency", 8).parts().isEmpty());
    }

    @Test
    void freeEnchantsCostNothing() {
        prices.lowestBin("ENCHANTMENT_TELEKINESIS_1", 900);
        assertEquals(0, price("telekinesis", 1).coins());
        assertTrue(price("telekinesis", 1).parts().isEmpty());
    }

    @Test
    void missingAndOddLevels() {
        assertEquals(1, price("sharpness", 6).unpriced());
        assertEquals(0, price("sharpness", 6).coins());
        assertDoesNotThrow(() -> price("??", Integer.MAX_VALUE));
        assertDoesNotThrow(() -> price("", Integer.MIN_VALUE));
    }
}
