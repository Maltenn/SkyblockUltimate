package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.MenuFocusRules.Reason.*;
import static io.github.maltenn.skyblockultimate.features.items.MenuFocusRules.reason;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.Prestige;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.UpgradeCost;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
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
        var market = new MenuFocus.Market(new FixedPrices().bazaar("ENCHANTMENT_SHARPNESS_5", 2, 1), null);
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

    private static SkyblockItem gear(String id, String type, Map<String, Object> data) {
        return new SkyblockItem(id, Optional.empty(), id, List.of(), 1, Optional.of(Rarity.RARE), type, false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), data);
    }

    private static SkyblockItem named(String id, String name, int count, String... lore) {
        return new SkyblockItem(id, Optional.empty(), name, List.of(lore), count, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    private Optional<MenuFocusRules.Reason> in(MenuFocusRules.Group group, SkyblockItem item) {
        return reason(item, group, ONLINE);
    }

    @Test
    void npcShopsKnowWhatTheyBuyAndWhatIsWorthMore() {
        var prices = new FixedPrices().name("JUNK", "Junk").name("RELIC", "Relic").npc("JUNK", 2)
                .name("ROD", "Blaze Rod").npc("ROD", 10).bazaar("ROD", 500, 400);
        var facts = new MenuFocus.Market(prices, null);
        var shop = MenuFocusRules.Group.NPC_SHOP;
        assertTrue(reason(named("JUNK", "Junk", 1), shop, facts).isEmpty());
        assertEquals(Optional.of(NPC_REFUSES), reason(named("RELIC", "Relic", 1), shop, facts));
        assertEquals(Optional.of(NPC_REFUSES), reason(named("PET", "Bee", 1), shop, facts));
        assertTrue(reason(named("RELIC", "Relic", 1, "Click to sell!"), shop, facts).isEmpty());
        assertTrue(reason(named("NEW_ITEM", "New", 1), shop, facts).isEmpty(), "not in the item list");
        assertTrue(reason(named("ROD", "Blaze Rod", 8), shop, facts).isEmpty(), "small change");
        assertEquals(Optional.of(NPC_CHEAP), reason(named("ROD", "Blaze Rod", 64), shop, facts));
        prices.valuation(Valuation.NPC);
        assertTrue(reason(named("ROD", "Blaze Rod", 64), shop, facts).isEmpty());
        assertEquals(Optional.of(DONATED_SELL), reason(gear("JUNK", "SWORD", Map.of("donated_museum", 1)), shop, facts));
    }

    @Test
    void salvageEquipmentAndStations() {
        var iron = gear("IRON_INGOT", "", Map.of());
        var helmet = gear("HELMET", "DUNGEON HELMET", Map.of());
        var unread = item("X", "");
        assertEquals(Optional.of(NON_GEAR), in(MenuFocusRules.Group.SALVAGE, iron));
        assertTrue(in(MenuFocusRules.Group.SALVAGE, helmet).isEmpty());
        assertTrue(in(MenuFocusRules.Group.SALVAGE, unread).isEmpty());
        assertEquals(Optional.of(DONATED_SALVAGE),
                in(MenuFocusRules.Group.SALVAGE, gear("X", "DUNGEON SWORD", Map.of("donated_museum", true))));
        assertTrue(in(MenuFocusRules.Group.EQUIPMENT, helmet).isEmpty());
        assertTrue(in(MenuFocusRules.Group.EQUIPMENT, gear("C", "CLOAK", Map.of())).isEmpty());
        assertEquals(Optional.of(NON_WEARABLE), in(MenuFocusRules.Group.EQUIPMENT, sword));
        assertEquals(Optional.of(NON_WEARABLE), in(MenuFocusRules.Group.EQUIPMENT, iron));
        assertTrue(in(MenuFocusRules.Group.EQUIPMENT, unread).isEmpty());
        assertEquals(Optional.of(NO_COMPOST), in(MenuFocusRules.Group.COMPOSTER, helmet));
        assertTrue(in(MenuFocusRules.Group.COMPOSTER, iron).isEmpty(), "nothing proves it before the Bazaar loads");
        var sold = new MenuFocusRules.PriceFacts() {
            @Override public boolean loaded() { return true; }
            @Override public boolean product(String id) { return !id.equals("NEW_CROP"); }
        };
        assertEquals(Optional.of(NO_COMPOST), reason(iron, MenuFocusRules.Group.COMPOSTER, sold));
        for (String id : List.of("WHEAT", "ENCHANTED_HAY_BALE", "INK_SACK:3", "INK_SACK-3", "FINE_FLOUR", "CONDENSED_FERMENTO",
                "BIOFUEL", "VOLTA", "OIL_BARREL", "SUNFLOWER_OIL", "ENCHANTED_SEEDS", "NEW_CROP")) {
            assertTrue(reason(gear(id, "", Map.of()), MenuFocusRules.Group.COMPOSTER, sold).isEmpty(), id);
        }
        assertEquals(Optional.of(NO_ATTRIBUTES), in(MenuFocusRules.Group.FUSION, helmet));
        assertTrue(in(MenuFocusRules.Group.FUSION, gear("H", "HELMET", Map.of("attributes", Map.of("mana", 2)))).isEmpty());
        assertTrue(in(MenuFocusRules.Group.EXCAVATOR, gear("SUSPICIOUS_SCRAP", "", Map.of())).isEmpty());
        assertTrue(in(MenuFocusRules.Group.EXCAVATOR, gear("C", "CHISEL", Map.of())).isEmpty());
        assertEquals(Optional.of(NON_EXCAVATOR), in(MenuFocusRules.Group.EXCAVATOR, iron));
        assertTrue(in(MenuFocusRules.Group.RESEARCH, item("CLAW_FOSSIL", "")).isEmpty());
        assertTrue(in(MenuFocusRules.Group.RESEARCH, item("HELIX", "")).isEmpty());
        assertEquals(Optional.of(NON_FOSSIL), in(MenuFocusRules.Group.RESEARCH, sword));
        assertTrue(in(MenuFocusRules.Group.BIRDFEEDER, item("YOGI_BERRY", "")).isEmpty());
        assertEquals(Optional.of(NON_BIRD_FOOD), in(MenuFocusRules.Group.BIRDFEEDER, sword));
    }

    @Test
    void bagsChestsAndRift() {
        assertTrue(in(MenuFocusRules.Group.POTION_BAG, named("POTION", "Speed VIII", 1)).isEmpty());
        assertTrue(in(MenuFocusRules.Group.POTION_BAG, named("X", "Speed VIII Potion", 1)).isEmpty());
        assertEquals(Optional.of(NON_POTION), in(MenuFocusRules.Group.POTION_BAG, sword));
        assertTrue(in(MenuFocusRules.Group.SEED_BASKET, item("INK_SACK:3", "")).isEmpty());
        assertEquals(Optional.of(NON_SEED), in(MenuFocusRules.Group.SEED_BASKET, item("NETHER_STALK", "")));
        assertTrue(in(MenuFocusRules.Group.WART_POUCH, item("NETHER_STALK", "")).isEmpty());
        assertEquals(Optional.of(NON_WART), in(MenuFocusRules.Group.WART_POUCH, item("SEEDS", "")));
        assertTrue(in(MenuFocusRules.Group.CANDY_BAG, named("GREEN_CANDY", "Green Candy", 9)).isEmpty());
        assertEquals(Optional.of(NON_CANDY), in(MenuFocusRules.Group.CANDY_BAG, sword));
        assertEquals(Optional.of(CHEST_BOUND), in(MenuFocusRules.Group.ISLAND_CHEST, item("X", "", "* Soulbound *")));
        assertTrue(in(MenuFocusRules.Group.ISLAND_CHEST, item("X", "", "* Co-op Soulbound *")).isEmpty());
        assertTrue(in(MenuFocusRules.Group.RIFT_CHEST, item("X", "", "a Rift-Transferable a")).isEmpty());
        assertTrue(in(MenuFocusRules.Group.RIFT_CHEST, item("X", "", "X Rift-Exported X")).isEmpty());
        assertEquals(Optional.of(NO_RIFT), in(MenuFocusRules.Group.RIFT_CHEST, sword));
        assertTrue(in(MenuFocusRules.Group.STORAGE, sword).isEmpty());
        assertEquals(Optional.of(MENU), in(MenuFocusRules.Group.STORAGE, item("SKYBLOCK_MENU", "")));
        var motes = new MenuFocus.Market(new FixedPrices().name("LARVA", "Larva").name("HEMO", "Hemovibe").motes("HEMO", 50), null);
        assertTrue(reason(item("HEMO", ""), MenuFocusRules.Group.MOTES, motes).isEmpty());
        assertEquals(Optional.of(NO_MOTES), reason(item("LARVA", ""), MenuFocusRules.Group.MOTES, motes));
        assertTrue(reason(item("NEW", ""), MenuFocusRules.Group.MOTES, motes).isEmpty());
    }

    @Test
    void menusRefuseSingleItems() {
        var bags = List.of("BASKET_OF_SEEDS", "BUILDERS_RULER", "BUILDERS_WAND", "NETHER_WART_POUCH",
                "NEW_YEAR_CAKE_BAG", "TRICK_OR_TREAT_BAG");
        for (String id : bags) assertEquals(Optional.of(STORAGE_REFUSED), in(MenuFocusRules.Group.STORAGE, item(id, "")));
        for (String id : List.of("BUILDERS_WAND", "CAT_TALISMAN", "CHEETAH_TALISMAN", "LYNX_TALISMAN",
                "PERSONAL_DELETOR_4000", "PERSONAL_DELETOR_7000")) {
            assertEquals(Optional.of(TRADE_REFUSED), in(MenuFocusRules.Group.TRADE, item(id, "")), id);
        }
        for (String id : List.of("BASKET_OF_SEEDS", "INFINIDIRT_WAND", "NETHER_WART_POUCH", "PRISMAPUMP",
                "CAT_TALISMAN", "CHEETAH_TALISMAN", "LYNX_TALISMAN")) {
            assertEquals(Optional.of(AUCTION_REFUSED), reason(item(id, ""), MenuFocusRules.Group.AUCTION, OFFLINE), id);
        }
        // SkyHanni-REPO lists the Deletors too, but 25 were on sale on 2026-12-24.
        assertTrue(reason(item("PERSONAL_DELETOR_7000", "ACCESSORY"), MenuFocusRules.Group.AUCTION, OFFLINE).isEmpty());
        // Each list belongs to its own menu.
        assertTrue(in(MenuFocusRules.Group.AUCTION, item("BUILDERS_WAND", "")).isEmpty());
        assertTrue(in(MenuFocusRules.Group.TRADE, item("PRISMAPUMP", "")).isEmpty());
        assertTrue(in(MenuFocusRules.Group.STORAGE, item("CAT_TALISMAN", "")).isEmpty());
        // Reforged and recombobulated, the name differs and the id does not.
        var reforged = new SkyblockItem("CAT_TALISMAN", Optional.empty(), "Itchy Cat Talisman", List.of(), 1,
                Optional.of(Rarity.RARE), "ACCESSORY", true, Optional.of("itchy"), 0, 0, false, Map.of(), Map.of(),
                List.of(), Optional.empty(), Map.of());
        assertEquals(Optional.of(TRADE_REFUSED), in(MenuFocusRules.Group.TRADE, reforged));
        // Lookalikes stay bright.
        for (var like : List.of(named("NEW_YEAR_CAKE", "New Year Cake", 1), named("PERSONAL_COMPACTOR_4000",
                "Personal Compactor 4000", 1), named("X", "Builder's Wand", 1), named("X", "Cat Talisman", 1))) {
            for (var group : List.of(MenuFocusRules.Group.STORAGE, MenuFocusRules.Group.TRADE, MenuFocusRules.Group.AUCTION)) {
                assertTrue(in(group, like).isEmpty(), like.name());
            }
        }
    }

    @Test
    void salvageTakesWhatEitherListNames() {
        var salvage = MenuFocusRules.Group.SALVAGE;
        var facts = new MenuFocus.Market(new FixedPrices(), new ItemUpgrades() {
            @Override public List<List<UpgradeCost>> starCosts(String id) { return List.of(); }
            @Override public Optional<Prestige> prestige(String id) { return Optional.empty(); }
            @Override public Optional<String> previousTier(String id) { return Optional.empty(); }
            @Override public List<UpgradeCost> salvages(String id) {
                return id.equals("CLAW_FOSSIL") ? List.of(new UpgradeCost(UpgradeCost.Kind.ESSENCE, "FOSSIL", 25)) : List.of();
            }
        });
        // No type on the rarity line, which alone would mean a material.
        assertTrue(reason(gear("EARTH_SHARD", "", Map.of()), salvage, facts).isEmpty());
        assertTrue(reason(gear("CLAW_FOSSIL", "", Map.of()), salvage, facts).isEmpty());
        assertEquals(Optional.of(NON_GEAR), reason(gear("IRON_INGOT", "", Map.of()), salvage, facts));
        var reforged = new SkyblockItem("SNOW_SUIT_HELMET", Optional.empty(), "Fierce Snow Suit Helmet", List.of(), 1,
                Optional.of(Rarity.EPIC), "", false, Optional.of("fierce"), 5, 0, false, Map.of(), Map.of(),
                List.of(), Optional.empty(), Map.of());
        assertTrue(reason(reforged, salvage, facts).isEmpty());
        // On neither list, but Kuudra armor can be salvaged: unknown stays bright.
        assertTrue(reason(gear("CRIMSON_HELMET", "HELMET", Map.of()), salvage, facts).isEmpty());
        assertEquals(Optional.of(DONATED_SALVAGE),
                reason(gear("ARACK", "SWORD", Map.of("donated_museum", 1)), salvage, facts));
    }

    @Test
    void shopContentsDecideByIsland() {
        var sell = new MenuItem(49, "minecraft:hopper", Optional.empty(), 1, "Sell Item", List.of("them to this Shop!"));
        var refuse = new MenuItem(33, "minecraft:barrier", Optional.empty(), 1, "Refuse Offer", List.of());
        var shop = new Menu("unknown", "Weaponsmith", Optional.empty(), 54, List.of(sell));
        assertEquals(MenuFocusRules.Group.NPC_SHOP, MenuFocusRules.group(shop, "hub"));
        assertEquals(MenuFocusRules.Group.MOTES, MenuFocusRules.group(shop, "the_rift"));
        assertEquals(MenuFocusRules.Group.OTHER, MenuFocusRules.group(
                new Menu("unknown", "Jack", Optional.empty(), 54, List.of(refuse, sell)), "garden"));
        var grubber = new Menu("unknown", "Motes Grubber", Optional.empty(), 54, List.of());
        assertEquals(MenuFocusRules.Group.MOTES, MenuFocusRules.group(grubber, "the_rift"));
        assertEquals(MenuFocusRules.Group.OTHER, MenuFocusRules.group(grubber, "hub"));
    }

    /** Hypixel's list as the menus ask it; ids are real, what a test needs that no item has is marked. */
    static ItemUpgrades list() {
        return new ItemUpgrades() {
            @Override public List<List<UpgradeCost>> starCosts(String id) { return List.of(); }
            @Override public Optional<Prestige> prestige(String id) { return Optional.empty(); }
            @Override public Optional<String> previousTier(String id) { return Optional.empty(); }
            @Override public boolean salvageable(String id) {
                return List.of("MAGMA_LORD_HELMET", "CAGED_WISP").contains(id);
            }
            @Override public Optional<Boolean> auctionable(String id) {
                return switch (id) {
                    case "AMBER_CRYSTAL", "BOOSTER_COOKIE", "ENCHANTED_BOOK", "ATTRIBUTE_SHARD" -> Optional.of(false);
                    case "FAKE_SHURIKEN", "PRISMAPUMP" -> Optional.of(true); // Made up for the Prismapump.
                    default -> Optional.empty();
                };
            }
            @Override public Optional<Boolean> tradeable(String id) {
                return switch (id) {
                    case "AMBER_CRYSTAL", "BOOSTER_COOKIE" -> Optional.of(false);
                    case "FAKE_SHURIKEN", "BUILDERS_WAND" -> Optional.of(true); // Made up for the wand.
                    default -> Optional.empty();
                };
            }
        };
    }

    @Test
    void hypixelsListComesBeforeOurs() {
        var auction = MenuFocusRules.Group.AUCTION;
        var trade = MenuFocusRules.Group.TRADE;
        var facts = new MenuFocus.Market(new FixedPrices(), list());
        assertEquals(Optional.of(AUCTION_REFUSED), reason(item("AMBER_CRYSTAL", ""), auction, facts));
        assertEquals(Optional.of(TRADE_REFUSED), reason(item("AMBER_CRYSTAL", ""), trade, facts));
        // Its yes beats our no, its silence does not.
        assertTrue(reason(item("PRISMAPUMP", ""), auction, facts).isEmpty());
        assertTrue(reason(item("BUILDERS_WAND", ""), trade, facts).isEmpty());
        assertEquals(Optional.of(AUCTION_REFUSED), reason(item("INFINIDIRT_WAND", ""), auction, facts));
        assertEquals(Optional.of(TRADE_REFUSED), reason(item("CAT_TALISMAN", ""), trade, facts));
        assertTrue(reason(sword, auction, facts).isEmpty(), "not said");
        // Soulbound lore first, even against a yes.
        var bound = item("FAKE_SHURIKEN", "", "* Soulbound *");
        assertEquals(Optional.of(AUCTION_BOUND), reason(bound, auction, facts));
        assertEquals(Optional.of(TRADE_BOUND), reason(bound, trade, facts));
        assertEquals(Optional.of(AUCTION_BOUND), reason(item("AMBER_CRYSTAL", "", "* Co-op Soulbound *"), auction, facts));
        // Without the list only ours is left.
        var none = new MenuFocus.Market(new FixedPrices(), null);
        assertTrue(reason(item("AMBER_CRYSTAL", ""), auction, none).isEmpty());
        assertTrue(reason(item("AMBER_CRYSTAL", ""), trade, none).isEmpty());
        assertEquals(Optional.of(AUCTION_REFUSED), reason(item("PRISMAPUMP", ""), auction, none));
    }

    @Test
    void booksAndShardsAreNotJudgedByOneId() {
        var facts = new MenuFocus.Market(new FixedPrices(), list());
        for (var group : List.of(MenuFocusRules.Group.AUCTION, MenuFocusRules.Group.TRADE)) {
            assertTrue(reason(book(Map.of("sharpness", 7)), group, facts).isEmpty());
            assertTrue(reason(item("ATTRIBUTE_SHARD", ""), group, facts).isEmpty());
        }
    }

    @Test
    void aBazaarProductSaysWhereItSells() {
        var auction = MenuFocusRules.Group.AUCTION;
        var cookie = item("BOOSTER_COOKIE", "");
        var loaded = new MenuFocusRules.PriceFacts() {
            @Override public boolean loaded() { return true; }
            @Override public boolean product(String id) { return !id.equals("AMBER_CRYSTAL"); }
            @Override public Optional<Boolean> auctionable(String id) { return list().auctionable(id); }
        };
        assertEquals(Optional.of(AUCTION_PRODUCT), reason(cookie, auction, loaded));
        assertEquals(Optional.of(AUCTION_REFUSED), reason(item("AMBER_CRYSTAL", ""), auction, loaded));
        assertTrue(reason(item("FAKE_SHURIKEN", ""), auction, loaded).isEmpty());
        // Before the prices are there.
        assertEquals(Optional.of(AUCTION_REFUSED), reason(cookie, auction, new MenuFocus.Market(new FixedPrices(), list())));
    }

    @Test
    void whatTheListSalvagesStaysBright() {
        var salvage = MenuFocusRules.Group.SALVAGE;
        var facts = new MenuFocus.Market(new FixedPrices(), list());
        assertTrue(reason(gear("MAGMA_LORD_HELMET", "", Map.of()), salvage, facts).isEmpty(), "type line not read");
        assertTrue(reason(gear("CAGED_WISP", "", Map.of()), salvage, facts).isEmpty());
        assertEquals(Optional.of(NON_GEAR), reason(gear("IRON_INGOT", "", Map.of()), salvage, facts));
        assertTrue(reason(gear("NEW_HELMET", "HELMET", Map.of()), salvage, facts).isEmpty(), "on no list");
    }
}
