package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CouponReadTest {
    static SkyblockItem item(String id, String name, int count, String... lore) {
        return new SkyblockItem(id, Optional.empty(), name, List.of(lore), count, Optional.empty(), "",
                false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    static MenuContents menu(String title, SkyblockItem... items) {
        return new MenuContents(Optional.of(new Menu(Menu.UNKNOWN, title, Optional.empty(), 54, List.of())), List.of(items));
    }

    static CouponRead read(SkyblockItem... items) {
        return CouponRead.read(menu("Agatha's Shop", items)).orElseThrow();
    }

    @Test void lastCostAndBlankBoundary() {
        var trade = read(item("MOONGLADE_RING", "Moonglade Ring", 1, "Cost", "???", "Costs",
                " 30x Agatha's Coupon", "Moonglade Talisman x1", "250,000 Coins", "29.1 Coins",
                " ", "Other text", "Click to trade!")).trades().getFirst();
        assertEquals(30, trade.coupons());
        assertEquals(250029.1, trade.coins());
        assertEquals(List.of(new CouponRead.Material("Moonglade Talisman", 1)), trade.materials());
        assertTrue(trade.available());
    }

    @Test void otherShopAndNonCouponCosts() {
        var claw = item("CLAW", "Claw", 1, "Cost:", "Miria's Coupon x1,250", "You can't afford this upgrade!");
        var trade = CouponRead.read(menu("Miria's Shop", claw)).orElseThrow().trades().getFirst();
        assertEquals(1250, trade.coupons());
        assertFalse(trade.available());
        assertTrue(read(claw, item("A", "Shiniest", 1, "Cost", "20 Starlyn Prize"),
                item("B", "Preview", 1, "Agatha's Coupon")).trades().isEmpty());
    }

    @Test void invalidatesEntireCost() {
        for (String bad : List.of("???", "0 Coins x2", "Moonglade Talisman x999999999999999999999",
                "999999999999999999999 Coins", "Agatha's Coupon", "Miria's Coupon")) {
            var page = read(item("A", "A", 1, "Cost", "Agatha's Coupon", bad));
            assertEquals(1, page.unread(), bad);
            assertTrue(page.trades().isEmpty());
        }
        assertEquals(1, read(item("A", "A", 1, "Cost", "99999999999999999999 Agatha's Coupon")).unread());
        assertEquals(1, read(item("A", "A", 1, "Cost", "Agatha's Coupon")).trades().getFirst().coupons());
    }
}
