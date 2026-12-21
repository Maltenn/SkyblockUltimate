package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class KeyShopTest {
    private MenuItem item(String id, String... lore) {
        return new MenuItem(10, "minecraft:stone", Optional.of(id), 1, "Kuudra Key", List.of(lore));
    }

    private Menu menu(String title, MenuItem... items) {
        return new Menu("unknown", title, Optional.empty(), 54, List.of(items));
    }

    @Test
    void bothShopsReadAllTiersById() {
        for (String name : List.of("Mage", "Barbarian")) {
            var faction = KeyFaction.fromName(name);
            var items = Arrays.stream(KeyTier.values()).map(t -> item(t.id, "Cost", "155,200 Coins",
                    faction.material + " x2", "Nether Star x2", "  ", "Hint")).toArray(MenuItem[]::new);
            var reading = KeyShop.read(menu(name + " Shop", items)).orElseThrow();
            assertEquals(faction, reading.faction());
            assertEquals(5, reading.offers().size());
            for (var offer : reading.offers().values()) assertEquals(new KeyShop.Offer(155200, 2, 2, true), offer);
        }
    }

    @Test
    void partialAndUnreadable() {
        var other = item("STONE", "Cost", "3 Coins");
        var coin = item("KUUDRA_TIER_KEY", "Hint", "345 Coins", "Nether Star x2");
        var bad = item(KeyTier.HOT.id, "Cost:", "4 Coins", "Other item x1");
        var offers = KeyShop.read(menu("Mage Shop", other, coin, bad)).orElseThrow().offers();
        assertEquals(2, offers.size());
        assertEquals(new KeyShop.Offer(345, 0, 0, false), offers.get(KeyTier.BASIC));
        assertFalse(offers.get(KeyTier.HOT).readable());
        assertTrue(KeyShop.read(menu("Mage Shop", other)).isEmpty());
        assertTrue(KeyShop.read(menu("Rift Shop", coin)).isEmpty());
    }
}
