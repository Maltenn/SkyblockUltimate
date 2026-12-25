package io.github.maltenn.skyblockultimate.domain.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.ItemGuard;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class MenuTypesTest {
    private final PatternCatalog catalog = new PatternCatalog();

    @Test
    void storageOnlyAllowsKnownContainers() {
        for (String title : List.of("Chest", "Large Chest", "Ender Chest", "Ender Chest (1/9)",
                "Jumbo Backpack (Slot #2)", "Small Backpack (Slot #12)", "Small Backpack ✦ (Slot #9)")) {
            assertTrue(MenuTypes.isStorage(catalog, title), title);
        }
        for (String title : List.of("Croesus", "Superpairs", "Chronomatron", "Ultrasequencer", "Storage",
                "Obsidian Chest", "Unknown Chest", "Click in order!")) {
            assertFalse(MenuTypes.isStorage(catalog, title), title);
        }
    }

    @Test
    void petPagesAndSearch() {
        for (String title : List.of("Pets", "(1/3) Pets", "Pets (1/3)", "Pets: \"a\"",
                "Pets: \"e\" (1/2)", "(6/6) Pets: \"e\"")) {
            assertEquals("pets", MenuTypes.recognise(catalog, title).orElseThrow().type());
        }
    }

    /** Titles from our own recordings and the reference mods: the arrow alone does not make a Bazaar menu. */
    @Test
    void otherMenusWithAnArrowAreNoBazaarPage() {
        for (String title : List.of("Stats ➜ Crit Damage", "Crit Damage ➜ Flat Bonuses", "Strength ➜ Additive Buffs",
                "(1/2) Health ➜ Flat Bonuses", "(1/3) Guide ➜ Professional",
                "The Hex ➜ Reforges", "Foraging ➜ Minions")) {
            assertEquals(Optional.empty(), recognise(title).map(MenuTypes.Recognised::type), title);
        }
        assertEquals("xp_tasks", recognise("Tasks ➜ Essence Shop").orElseThrow().type());
        for (String title : List.of("Core ➜ Bank Upgrades", "Mining ➜ Rock Milestones")) {
            assertEquals("xp_task", recognise(title).orElseThrow().type(), title);
        }
        for (String title : List.of("Mining ➜ Cobblestone", "Cobblestone ➜ Instant Buy", "Oddities ➜ Essence",
                "Oddities ➜ Events", "(1/4) Enchantments ➜ Normal Enc", "Combat ➜ The End")) {
            assertEquals("bazaar_item", recognise(title).orElseThrow().type(), title);
        }
    }

    MenuTypesTest() {
        MenuTypes.register(catalog);
    }

    @Test
    void strandColours() {
        assertEquals('c', color("\u00a7c\u00a7lDNA"));
        assertEquals('9', color("\u00a7r\u00a79DNA"));
        assertEquals('a', color("\u00a7l\u00a7o\u00a7aDNA"));
        assertEquals('\0', color("DNA"));
    }

    private char color(String name) {
        return MenuState.item(new SlotItem(9, "paper", null, 1, new GameText("DNA", name), List.of())).nameColor();
    }

    private Optional<MenuTypes.Recognised> recognise(String title) {
        return MenuTypes.recognise(catalog, title);
    }

    @Test
    void brewingStandByItsWholeTitle() {
        assertEquals("brewing_stand", recognise("Brewing Stand").orElseThrow().type());
        assertTrue(recognise("Brewing Stand Recipe").isEmpty());
    }

    @Test
    void lift() {
        assertEquals("lift", recognise("Lift").orElseThrow().type());
    }

    @Test
    void activeEffectsCarriesPageEvidence() {
        assertEquals("effects", recognise("Active Effects").orElseThrow().type());
        var page = recognise("(1/2) Active Effects").orElseThrow();
        assertEquals("effects", page.type());
        assertEquals(Optional.of("1/2"), page.detail());
    }

    @Test
    void referenceVariantsOfMenuTitles() {
        var search = recognise("Auctions: \"hyperion\"").orElseThrow();
        assertEquals("auctions_browser", search.type());
        assertEquals(Optional.of("hyperion"), search.detail());
        assertEquals("auctions_browser", recognise("Auctions: \"New Year C").orElseThrow().type());
        assertEquals("bestiary", recognise("Fishing ➜ Lava").orElseThrow().type());
        assertEquals("bazaar_item", recognise("Farming ➜ Wheat").orElseThrow().type());
        assertEquals("sack", recognise("Enchanted Agronomy Sack").orElseThrow().type());
        assertEquals("contacts", recognise("Abiphone X Plus").orElseThrow().type());
        assertEquals("player_trade", recognise("You     1").orElseThrow().type());
    }

    @Test
    void progressMenusAreNotBazaarItems() {
        assertEquals("xp_tasks", recognise("Tasks ➜ Core").orElseThrow().type());
        assertEquals("xp_tasks", recognise("Ways to Level Up").orElseThrow().type());
        assertEquals("bazaar_item", recognise("Mining ➜ Iron").orElseThrow().type());
        assertEquals("bestiary", recognise("Fishing ➜ Lava").orElseThrow().type());
        assertEquals("fast_travel", recognise("Hub Warps").orElseThrow().type());
        assertEquals("catacombs_profile", recognise("Catacombs Profile").orElseThrow().type());
    }

    @Test
    void terminalLetters() {
        for (String letter : List.of("A", "S")) {
            var match = recognise("What starts with: '" + letter + "'?").orElseThrow();
            assertEquals("terminal_starts_with", match.type());
            assertEquals(Optional.of(letter), match.detail());
        }
    }

    @Test
    void recognisesTitlesAndTheirVaryingPart() {
        assertEquals("create_bin_auction", recognise("Create BIN Auction").orElseThrow().type());
        assertEquals("create_auction", recognise("Create Auction").orElseThrow().type());
        assertEquals("auction_house", recognise("Auction House").orElseThrow().type());
        assertEquals("your_skills", recognise("Your Skills").orElseThrow().type());
        assertEquals("skill", recognise("Farming Skill").orElseThrow().type());
        assertEquals(Optional.of("Farming"), recognise("Bazaar ➜ Farming").orElseThrow().detail());
        MenuTypes.Recognised item = recognise("Farming ➜ Enchanted Hay Bale").orElseThrow();
        assertEquals("bazaar_item", item.type());
        assertEquals(Optional.of("Enchanted Hay Bale"), item.detail());
        assertEquals(Optional.of("Cobblestone Minion"), recognise("Cobblestone Minion XI").orElseThrow().detail());
        assertEquals(Optional.of("1/3"), recognise("Pets (1/3)").orElseThrow().detail());
        assertEquals(Optional.empty(), recognise("Pets").orElseThrow().detail());
        assertEquals("collection_category", recognise("Mining Collections").orElseThrow().type());
        assertEquals("collection", recognise("Chili Pepper Collection IX").orElseThrow().type());
        assertEquals("slayer_rng", recognise("Revenant Horror RNG Meter").orElseThrow().type());
        assertEquals("heart_of_the_mountain", recognise("Heart of the Mountain").orElseThrow().type());
        assertEquals("quiver", recognise("Quiver").orElseThrow().type());
        assertEquals(Optional.of("2/3"), recognise("(2/3) Quiver").orElseThrow().detail());
        assertTrue(recognise("Large Chest").isEmpty());
        assertEquals(Optional.empty(), recognise("Croesus").orElseThrow().detail());
        assertEquals(Optional.of("2/3"), recognise("(2/3) Croesus").orElseThrow().detail());
        assertTrue(recognise("Croesus (2/3)").isEmpty());
    }

    @Test
    void protectionUsesShopContentsAndExcludesVisitorsAndRift() {
        var sell = new GuardMenus.Icon("Sell Inventory", List.of());
        var visitor = new GuardMenus.Icon("Accept Offer", List.of());
        var buyback = new GuardMenus.Icon("Dirt", List.of("Click to buyback!", "Cost: 1 coin"));
        assertEquals(Optional.of(Action.SELL), GuardMenus.classify(catalog, "hub", "Farm Merchant", List.of(sell)));
        assertEquals(Optional.of(Action.SELL), GuardMenus.classify(catalog, "hub", "Shop", List.of(buyback)));
        assertTrue(GuardMenus.classify(catalog, "hub", "Shop", List.of()).isEmpty());
        assertTrue(GuardMenus.classify(catalog, "the_rift", "Shop", List.of(sell)).isEmpty());
        assertTrue(GuardMenus.classify(catalog, "garden", "Sam", List.of(sell, visitor)).isEmpty());
        assertEquals(Optional.of(Action.TRADE), GuardMenus.classify(catalog, "hub", "You   Player", List.of()));
        assertEquals(Optional.of(Action.SALVAGE), GuardMenus.classify(catalog, "hub", "Salvage Items", List.of()));
        assertTrue(GuardMenus.bulk(catalog, Action.SELL, "Sell All"));
        assertTrue(GuardMenus.bulk(catalog, Action.SELL, sell.name()));
        assertTrue(!GuardMenus.bulk(catalog, Action.SELL, "Sell Item"));
        assertTrue(GuardMenus.bulk(catalog, Action.SALVAGE, "Salvage Items"));
    }

    @Test
    void quickCraftOnlyGuardsClickableSuggestions() {
        var icon = new GuardMenus.Icon("Gem", List.of("LEGENDARY", "Click to craft!"));
        for (String title : List.of("Craft Item", "Quick Crafting")) {
            assertEquals(Optional.of(Action.CRAFT), GuardMenus.classify(catalog, "hub", title,
                    List.of(icon, new GuardMenus.Icon("Sell Item", List.of()))));
            assertTrue(GuardMenus.classify(catalog, "the_rift", title, List.of(icon)).isEmpty());
        }
        for (int slot : List.of(16, 25, 34)) {
            assertTrue(GuardMenus.quickCraft(catalog, "Craft Item", slot, icon));
        }
        assertFalse(GuardMenus.quickCraft(catalog, "Craft Item", 23, icon));
        assertFalse(GuardMenus.quickCraft(catalog, "Craft Item", 11, icon));
        assertFalse(GuardMenus.quickCraft(catalog, "Shop", 16, icon));
        assertFalse(GuardMenus.quickCraft(catalog, "Craft Item", 16,
                new GuardMenus.Icon("Quick Crafting Slot", icon.lore())));
        assertFalse(GuardMenus.quickCraft(catalog, "Quick Crafting", 11,
                new GuardMenus.Icon("Gem", List.of("LEGENDARY"))));
        for (String line : List.of("Ctrl + Click to craft!", "Cmd+Click to craft")) {
            assertTrue(GuardMenus.quickCraft(catalog, "Quick Crafting", 11,
                    new GuardMenus.Icon("Gem", List.of(line))));
        }
        var item = GuardMenus.iconItem(icon, 2);
        assertEquals(ItemGuard.MENU_ICON_ID, item.id());
        assertEquals(Optional.of(Rarity.LEGENDARY), item.rarity());
        assertEquals(2, item.count());
    }

    @Test
    void everyExampleIsRecognisedAsItsOwnType() {
        // Order matters: an earlier, more general type must not take a later type's titles.
        for (MenuTypes.Type type : MenuTypes.ALL) {
            for (String example : type.pattern().examples()) {
                assertEquals(type.id(), recognise(example).orElseThrow().type(), example);
            }
        }
        assertEquals(MenuTypes.ALL.size(), new HashSet<>(MenuTypes.ids()).size(), "type ids are unique");
    }

    @Test
    void onlyAPlacedChestIsAChest() {
        assertTrue(MenuTypes.isChest("Chest"));
        assertTrue(MenuTypes.isChest("Large Chest"));
        for (String menu : new String[] {"SkyBlock Menu", "Ender Chest", "Gold Chest", "Bedrock Chest"}) {
            assertFalse(MenuTypes.isChest(menu), menu);
        }
    }

    /** Hypixel's shop button reads "Click items in your inventory to sell them": a plain click is enough. */
    @Test
    void aPlainClickHandsAnItemOverToo() {
        for (Action action : List.of(Action.SELL, Action.SALVAGE, Action.TRADE)) {
            assertEquals(List.of(action, Action.MOVE), GuardMenus.ownItemClick(Optional.of(action), true));
            assertEquals(List.of(Action.MOVE), GuardMenus.ownItemClick(Optional.of(action), false), "putting one down");
        }
        assertEquals(List.of(Action.MOVE), GuardMenus.ownItemClick(Optional.of(Action.CRAFT), true));
        assertEquals(List.of(Action.MOVE), GuardMenus.ownItemClick(Optional.empty(), true));
    }
}
