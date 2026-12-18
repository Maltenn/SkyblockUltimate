package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.ShopTrade.*;

class ShopTradeTest {
    private final Map<String, String> ids = Map.of("Green Candy", "GREEN_CANDY", "Bat Talisman", "BAT_TALISMAN",
            "Rusty Coin", "RUSTY_COIN", "Busted Belt Buckle", "BUSTED_BELT_BUCKLE", "Old Leather Boot", "OLD_LEATHER_BOOT");

    static SkyblockItem item(String json, String name, int count, String... costs) {
        var lore = new ArrayList<>(List.of("Cost"));
        lore.addAll(List.of(costs));
        lore.addAll(List.of("", "Click to trade!"));
        return ItemReader.read(ItemReader.parseJson(json), name, lore, count).orElseThrow();
    }

    static SkyblockItem trade(String id, String name, String... costs) {
        return item("{\"id\":\"" + id + "\"}", name, 1, costs);
    }

    private ShopTrade parse(SkyblockItem item) {
        return ShopTrade.read(item, n -> Optional.ofNullable(ids.get(n))).orElseThrow();
    }

    @Test
    void candy() {
        assertEquals(List.of(new Material("Green Candy", Optional.of("GREEN_CANDY"), 80)),
                parse(trade("CANDY_RING", "Candy Ring", "Green Candy x80")).costs());
        var book = item("{\"id\":\"ENCHANTED_BOOK\",\"enchantments\":{\"sugar_rush\":1}}",
                "Sugar Rush I", 1, "Green Candy x64", "250,000 Coins");
        var green = new Material("Green Candy", Optional.of("GREEN_CANDY"), 64);
        assertEquals(List.of(green, new Coins(250000)), parse(book).costs());
        assertEquals(List.of(green, new Material("Bat Talisman", Optional.of("BAT_TALISMAN"), 1)),
                parse(trade("BAT_RING", "Bat Ring", "Green Candy x64", "Bat Talisman")).costs());
    }

    @Test
    void indented() {
        var cap = parse(trade("GOLD_BOTTLE_CAP", "Gold Bottle Cap", "  Rusty Coin x512",
                "Busted Belt Buckle x64", "8x Old Leather Boot"));
        assertEquals(List.of(new Material("Rusty Coin", Optional.of("RUSTY_COIN"), 512),
                new Material("Busted Belt Buckle", Optional.of("BUSTED_BELT_BUCKLE"), 64),
                new Material("Old Leather Boot", Optional.of("OLD_LEATHER_BOOT"), 8)), cap.costs());
    }

    @Test
    void currencies() {
        assertEquals(List.of(new Material("Wither Essence", Optional.of("ESSENCE_WITHER"), 1500)),
                parse(trade("A", "A", "1,500 Wither Essence")).costs());
        assertEquals(List.of(new Material("Copper", Optional.empty(), 250)), parse(trade("A", "A", "250 Copper")).costs());
        assertTrue(ShopTrade.read(trade("A", "A", "1,500 Bits"), n -> Optional.empty()).isEmpty());
        assertFalse(parse(trade("A", "A", "???")).readable());
        assertEquals(List.of(new Coins(29.1)), parse(trade("A", "A", "29.1 Coins")).costs());
    }

    @Test
    void lastBlockOnly() {
        for (var lore : List.of(List.of("Cost", "1 Coin"), List.of("1 Coin", "Click to trade!"),
                List.of("Cost", "", "Click to buy!"))) {
            var item = ItemReader.read(ItemReader.parseJson("{\"id\":\"A\"}"), "A", lore, 1).orElseThrow();
            assertTrue(ShopTrade.read(item, n -> Optional.empty()).isEmpty());
        }
        assertEquals(List.of(new Coins(9)), parse(trade("A", "A", "1 Coin", "", "Cost:", "9 Coins", "",
                "10 Coins")).costs());
    }
}
