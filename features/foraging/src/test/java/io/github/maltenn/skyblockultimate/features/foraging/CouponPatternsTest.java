package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import org.junit.jupiter.api.Test;
import static io.github.maltenn.skyblockultimate.features.foraging.CouponPatterns.*;
import static org.junit.jupiter.api.Assertions.*;

class CouponPatternsTest {
    @Test void catalogue() {
        var catalog = new PatternCatalog();
        catalog.observed("SkyHanni StarlynSisterType.kt", SHOP);
        catalog.observed("SkyHanni SkyblockCurrency.kt utils.currency.amount", COINS);
        catalog.observed("SkyHanni LoreCostUtils.kt trade.click", CLICK);
        catalog.observed("SkyHanni ItemUtils.kt isAnySoulbound", BOUND);
        catalog.unverified(COST, MATERIAL);
        for (var pattern : ALL) {
            for (String line : pattern.examples()) assertTrue(catalog.compiled(pattern).matcher(line).matches(), line);
        }
        assertFalse(catalog.compiled(CLICK).matcher("Right Click to preview!").matches());
        assertFalse(catalog.compiled(SHOP).matcher("Agatha's Shopkeeper").matches());
        assertFalse(catalog.compiled(COST).matcher("Miria's Coupon x1,25").matches());
    }
}
