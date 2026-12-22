package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.MenuFocusRules.Reason.*;
import static io.github.maltenn.skyblockultimate.features.items.MenuFocusRules.reason;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class MenuFocusRulesTest {
    private record Market(boolean loaded) implements MenuFocusRules.PriceFacts {
        @Override public boolean product(String id) {
            assertTrue(loaded);
            return id.equals("ENCHANTED_DIAMOND");
        }
    }

    private static final Market ONLINE = new Market(true);
    private static final Market OFFLINE = new Market(false);
    private final SkyblockItem sword = item("HYPERION", "SWORD");
    private final SkyblockItem sack = item("LARGE_MINING_SACK", "");
    private final SkyblockItem product = item("ENCHANTED_DIAMOND", "");

    static SkyblockItem item(String id, String type, String... lore) {
        return new SkyblockItem(id, Optional.empty(), id, List.of(lore), 1, Optional.empty(), type, false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    @Test
    void auctionAndTrade() {
        for (String line : List.of("* Soulbound *", "* Co-op Soulbound *")) {
            var bound = item("HYPERION", "SWORD", "Lore", line);
            assertEquals(Optional.of(AUCTION_BOUND), reason(bound, "auction_house", "", OFFLINE));
            assertEquals(Optional.of(TRADE_BOUND), reason(bound, "player_trade", "", ONLINE));
        }
        for (String type : List.of("auction_house", "create_bin_auction", "create_auction")) {
            assertEquals(Optional.of(AUCTION_SACK), reason(sack, type, "", OFFLINE));
            assertEquals(Optional.of(AUCTION_PRODUCT), reason(product, type, "", ONLINE));
            assertTrue(reason(product, type, "", OFFLINE).isEmpty());
            assertTrue(reason(sword, type, "", ONLINE).isEmpty());
        }
        assertEquals(Optional.of(TRADE_SACK), reason(sack, "player_trade", "", OFFLINE));
        assertTrue(reason(product, "player_trade", "", ONLINE).isEmpty());
    }

    @Test
    void bazaarNeedsPrices() {
        for (String type : List.of("bazaar_category", "bazaar_item")) {
            assertEquals(Optional.of(NON_PRODUCT), reason(sword, type, "", ONLINE));
            assertTrue(reason(product, type, "", ONLINE).isEmpty());
            assertTrue(reason(sword, type, "", OFFLINE).isEmpty());
        }
    }

    @Test
    void booksAndShardsFollowTheirBazaarProduct() {
        var market = new MenuFocus.Market(new FixedPrices().bazaar("ENCHANTMENT_SHARPNESS_5", 2, 1));
        var loaded = new MenuFocusRules.PriceFacts() {
            @Override public boolean loaded() { return true; }
            @Override public boolean product(String id) { return market.product(id); }
            @Override public String key(SkyblockItem item) { return market.key(item); }
        };
        assertTrue(reason(book(Map.of("sharpness", 5)), "bazaar_category", "", loaded).isEmpty());
        assertEquals(Optional.of(NON_PRODUCT),
                reason(book(Map.of("sharpness", 5, "smite", 5)), "bazaar_category", "", loaded));
        assertTrue(reason(item("ATTRIBUTE_SHARD", ""), "bazaar_category", "", loaded).isEmpty());
        assertEquals(Optional.of(NON_PRODUCT), reason(sword, "bazaar_category", "", loaded));
    }

    private static SkyblockItem book(Map<String, Integer> enchantments) {
        return ItemReader.read(Map.of("id", "ENCHANTED_BOOK", "enchantments", enchantments),
                "Enchanted Book", List.of(), 1).orElseThrow();
    }

    @Test
    void bagsUseTypeOrIdAndExactSackTitle() {
        for (String type : List.of("", "ACCESSORY", "HATCESSORY", "DUNGEON ACCESSORY")) {
            assertTrue(reason(item("X", type), "accessory_bag", "", ONLINE).isEmpty());
        }
        assertEquals(Optional.of(NON_ACCESSORY), reason(sword, "accessory_bag", "", ONLINE));
        assertEquals(Optional.of(NON_SACK), reason(sword, "sack", "Sack of Sacks", ONLINE));
        assertTrue(reason(sack, "sack", "Sack of Sacks", ONLINE).isEmpty());
        assertTrue(reason(sword, "sack", "Large Mining Sack", ONLINE).isEmpty());
        assertFalse(MenuFocusPatterns.SACK_OF_SACKS.compiled().matcher("Large Mining Sack").matches());
        assertTrue(reason(sword, "unknown", "Sack of Sacks", ONLINE).isEmpty());
    }

    @Test
    void menuStarAndUnknownItems() {
        var star = item("SKYBLOCK_MENU", "");
        for (String type : List.of("auction_house", "create_bin_auction", "create_auction",
                "bazaar_category", "bazaar_item", "player_trade", "accessory_bag", "sack")) {
            assertEquals(Optional.of(MENU), reason(star, type, "Sack of Sacks", OFFLINE));
            assertTrue(reason(item("", "SWORD", "* Soulbound *"), type, "Sack of Sacks", ONLINE).isEmpty());
        }
        assertTrue(reason(star, "anvil", "Anvil", ONLINE).isEmpty());
        assertTrue(reason(star, "sack", "Large Mining Sack", ONLINE).isEmpty());
    }
}
