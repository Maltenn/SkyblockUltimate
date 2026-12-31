package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static io.github.maltenn.skyblockultimate.features.items.NpcShopProfit.*;
import static io.github.maltenn.skyblockultimate.features.items.ShopTradeTest.*;
import static org.junit.jupiter.api.Assertions.*;

class NpcShopProfitTest {
    @TempDir Path folder;
    private ReplayHarness game;
    private Settings settings;
    private final List<Map<String, Object>> events = new ArrayList<>();
    private final SkyblockItem ring = trade("CANDY_RING", "Candy Ring", "Green Candy x80");

    @BeforeEach
    void setup() {
        game = ReplayHarness.withServices(folder, InstantSource.fixed(Instant.EPOCH),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().services().get(Settings.class);
        treats();
        game.prices().name("GREEN_CANDY", "Green Candy").npc("GREEN_CANDY", 1200).npc("CANDY_RING", 696000);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("hub");
        game.services().triggers().listen(Id.of("items.npc_shop_profit"), events::add);
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), () -> game.errors().toString());
    }

    private MenuContents menu(String type, String title, SkyblockItem... items) {
        var slots = new ArrayList<MenuItem>();
        for (var i : items) {
            slots.add(new MenuItem(10 + slots.size(), "paper", Optional.of(i.id()), i.count(), i.name(), i.lore()));
        }
        var menu = new Menu(type, title, Optional.empty(), 54, slots);
        return new MenuContents(Optional.of(menu), List.of(items));
    }

    private String panel(MenuContents contents) {
        var panels = game.services().menuPanels();
        for (int i = 0; i < 20; i++) panels.tick();
        panels.update(contents, Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(200, 100);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    private Optional<SlotDecoration> mark(MenuContents contents) {
        var menu = contents.menu().orElseThrow();
        return game.services().slotOverlays().menuSlotDecoration(menu.items().getFirst(), menu);
    }

    private List<String> lines(SkyblockItem item, boolean shift) {
        return game.services().tooltips().lines(item, shift).stream().map(TooltipLine::text).toList();
    }

    @Test
    void couponPanelOnlyReplacesCard() {
        var enabled = io.github.maltenn.skyblockultimate.api.setting.Setting.toggle("foraging.coupons.enabled", true);
        var panelSwitch = io.github.maltenn.skyblockultimate.api.setting.Setting.toggle("foraging.coupons.panel", true);
        game.prices().name("AGATHA_COUPON", "Agatha's Coupon").bazaar("AGATHA_COUPON", 11000, 10000);
        var treat = trade("CANDY_RING", "Candy Ring", "Agatha's Coupon x30");
        var shop = menu(Menu.UNKNOWN, "Agatha's Shop", treat);
        assertFalse(panel(shop).contains("Resale"));
        var tooltip = lines(treat, true);
        assertTrue(tooltip.stream().anyMatch(line -> line.contains("Per Agatha's Coupon")), tooltip.toString());
        assertTrue(mark(shop).isPresent());
        assertTrue(game.session().values().get(BEST).isPresent());
        for (var key : List.of(enabled, panelSwitch)) {
            settings.set(key, false);
            assertTrue(panel(shop).contains("Resale"));
            assertEquals(tooltip, lines(treat, true));
            settings.set(key, true);
            assertFalse(panel(shop).contains("Resale"));
        }
        assertFalse(panel(menu(Menu.UNKNOWN, "Miria's Shop", ring)).contains("Resale"));
        assertTrue(panel(menu(Menu.UNKNOWN, "Fear Mongerer", ring)).contains("Resale"));
    }

    @Test
    void fearMongerer() {
        game.prices().name("PURPLE_CANDY", "Purple Candy").npc("PURPLE_CANDY", 200)
                .npc("CANDY_TALISMAN", 20000).lowestBin("BLACK_CAT;4", 500000)
                .bazaar("ENCHANTMENT_SUGAR_RUSH_1", 600000, 400000);
        var book = item("{\"id\":\"ENCHANTED_BOOK\",\"enchantments\":{\"sugar_rush\":1}}",
                "Sugar Rush I", 1, "Green Candy x64", "250,000 Coins");
        var cat = item("{\"id\":\"PET\",\"petInfo\":{\"type\":\"BLACK_CAT\",\"tier\":\"LEGENDARY\",\"exp\":0}}",
                "Black Cat", 1, "Purple Candy x2,000");
        var shop = menu(Menu.UNKNOWN, "Fear Mongerer", ring,
                trade("CANDY_TALISMAN", "Candy Talisman", "Green Candy x16"), book, cat);
        String text = panel(shop);
        assertTrue(text.contains("+600k") && text.contains("Candy Ring") && text.contains("Best per Green Candy"), text);
        for (var other : List.of("Sugar Rush I", "Black Cat", "Candy Talisman")) {
            assertTrue(text.indexOf("Candy Ring") < text.indexOf(other), text);
        }
        assertEquals(SlotDecoration.text("600k", SlotText.GREEN), mark(shop).orElseThrow());
        var values = game.session().values();
        assertEquals("Candy Ring", values.get(BEST).orElseThrow());
        assertEquals(600000L, values.get(BEST_PROFIT).orElseThrow());
        assertEquals(3L, values.get(PROFITABLE).orElseThrow());
        assertEquals(4L, values.get(PRICED).orElseThrow());
        assertEquals(4L, values.get(TRADES).orElseThrow());
        game.kernel().events().post(new MenuChanged(shop.menu(), shop.menu()));
        panel(shop);
        assertEquals(List.of(Map.of("shop", "Fear Mongerer", "item", "Candy Ring", "profit", 600000L,
                "profitable", 3L)), events);
        game.kernel().events().post(new MenuChanged(shop.menu(), Optional.empty()));
        panel(shop);
        assertEquals(2, events.size());
    }

    @Test
    void junkerJoel() {
        game.prices().name("RUSTY_COIN", "Rusty Coin").npc("RUSTY_COIN", 10)
                .name("BUCKLE", "Busted Belt Buckle").npc("BUCKLE", 50).name("BOOT", "Old Leather Boot")
                .npc("ART", 2100000).npc("CAP", 3000000).npc("JUNK", 900);
        var artifact = trade("ART", "Junk Artifact", "Old Leather Boot", "Busted Belt Buckle x4", "Rusty Coin x32");
        var shop = menu(Menu.UNKNOWN, "Junker Joel", artifact,
                trade("CAP", "Gold Bottle Cap", "Rusty Coin x512", "Busted Belt Buckle x64", "Old Leather Boot x8"),
                trade("JUNK", "Junk Talisman", "Rusty Coin x32"));
        String text = panel(shop);
        // The boot is the one cost without a price: the card says what it earns.
        assertEquals(2, text.split("Per Old Leather Boot", -1).length - 1, text);
        assertTrue(text.indexOf("Junk Talisman") < text.indexOf("Junk Artifact"));
        assertEquals(1L, game.session().values().get(PRICED).orElseThrow());
        assertTrue(mark(shop).isEmpty());
        assertTrue(lines(artifact, false).stream().noneMatch(l -> l.contains("no price")), "the line per boot says it");
        assertTrue(lines(artifact, true).contains("Old Leather Boot: no price"));
    }

    /** Hypixel's item list gives Fishy Treats a price of 500 and binds them to the co-op. */
    private void treats() {
        game.kernel().services().register(ItemUpgrades.class, new ItemUpgrades() {
            @Override
            public List<List<UpgradeCost>> starCosts(String id) {
                return List.of();
            }

            @Override
            public Optional<Prestige> prestige(String id) {
                return Optional.empty();
            }

            @Override
            public Optional<String> previousTier(String id) {
                return Optional.empty();
            }

            @Override
            public Optional<Binding> soulbound(String id) {
                return id.equals("FISHY_TREAT") ? Optional.of(Binding.COOP) : Optional.empty();
            }
        });
    }

    /** Costs from NotEnoughUpdates-REPO's Lukas the Aquarist; menu wording from SkyHanni FishyTreatProfit.kt and LoreCostUtils.kt. */
    @Test
    void lukasTheAquarist() {
        game.prices().name("FISHY_TREAT", "Fishy Treat").name("ENCHANTED_COOKED_FISH", "Enchanted Cooked Cod")
                .name("SEAL_TALISMAN", "Seal Talisman").npc("ENCHANTED_COOKED_FISH", 10000)
                .npc("STONE", 7280000).npc("BAG", 480000).npc("BOOK", 6400).npc("FISHY_TREAT", 500);
        var stone = trade("STONE", "Cod Minion XII Upgrade Stone", "Enchanted Cooked Cod x16", "2,000,000 Coins",
                "Fishy Treat x256");
        var bag = trade("BAG", "Seal's Treat Bag", "Fishy Treat x16");
        var ring = trade("SEAL_RING", "Seal Ring", "Seal Talisman", "Fishy Treat x256");
        var shop = menu(Menu.UNKNOWN, "Lukas the Aquarist", ring, trade("BOOK", "Tidal I", "Fishy Treat x64"), bag, stone);
        String text = panel(shop);
        assertTrue(text.contains("Coins per Fishy Treat") && text.contains("30k") && text.contains("20k"), text);
        assertFalse(text.contains("Best per") || text.contains("Per Fishy Treat") || text.contains("+"), text);
        // 480k / 16 = 30k beats (7.28M - 2M - 160k) / 256 = 20k, though the stone's profit is ten times the bag's.
        // The ring's own price is unknown, so it is only counted.
        var order = List.of("Seal's Treat Bag", "Cod Minion", "Tidal I");
        for (int i = 1; i < order.size(); i++) assertTrue(text.indexOf(order.get(i - 1)) < text.indexOf(order.get(i)), text);
        assertTrue(text.contains("1 without a price") && !text.contains("Seal Ring"), text);
        assertTrue(lines(stone, false).contains("Per Fishy Treat: 20k · sells 500"), lines(stone, false).toString());
        game.prices().npc("STONE", 1000000);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        text = panel(shop);
        assertTrue(text.indexOf("Tidal I") < text.indexOf("Cod Minion") && text.contains("−4.5k"), text);
        assertEquals("Seal's Treat Bag", game.session().values().get(BEST).orElseThrow());
    }

    @Test
    void tradesYouCannotPayFor() {
        var lore = List.of("Cost", "Green Candy x80", "", "You can't afford this upgrade!");
        var poor = ItemReader.read(Map.of("id", "CANDY_RING"), "Candy Ring", lore, 1).orElseThrow();
        assertTrue(lines(poor, false).contains("Resale 696k · profit +600k"));
        assertTrue(panel(menu(Menu.UNKNOWN, "Fear Mongerer", poor)).contains("+600k"));
        // Upgrade menus use the same line: an icon nobody buys is not a trade.
        var perk = ItemReader.read(Map.of("id", "PERK_ICON"), "Perk", lore, 1).orElseThrow();
        assertTrue(lines(perk, false).stream().noneMatch(line -> line.startsWith("Resale")));
        assertFalse(panel(menu(Menu.UNKNOWN, "Upgrades", perk)).contains("Resale"));
    }

    @Test
    void terry() {
        location("winter");
        game.prices().name("ICE_HUNK", "Hunk of Ice").npc("ICE_HUNK", 100).npc("SALT_CUBE", 64000);
        var salt = trade("SALT_CUBE", "Salt Cube", "Hunk of Ice x64");
        assertTrue(panel(menu(Menu.UNKNOWN, "Terry", salt)).contains("+57.6k"));
        assertTrue(lines(salt, false).contains("Per Hunk of Ice: 1k · sells 100"));
    }

    @Test
    void stack() {
        game.prices().npc("A", 5000);
        var stack = item("{\"id\":\"A\"}", "Stack", 8, "1,000 Coins");
        assertTrue(panel(menu(Menu.UNKNOWN, "Shop", stack)).contains("Stack ×8"));
        // Live recording 2026-12-14, Anita: the name already carries the count.
        var pumps = item("{\"id\":\"A\"}", "Prismapump x4", 4, "1,000 Coins");
        var medals = item("{\"id\":\"A\"}", "Medal Thing", 1, "Gold medal x2");
        var dear = item("{\"id\":\"A\"}", "Dear Thing", 1, "9,000 Coins");
        for (String title : List.of("Anita", "SkyMart Farming Essentials", "(1/2) SkyMart Farming Essentials", "Pesthunter's Wares")) {
            String beside = panel(menu(Menu.UNKNOWN, title, medals, pumps, dear));
            assertTrue(beside.contains("Prismapump ×4"), "coins alone are not on the Garden card: " + title);
            assertFalse(beside.contains("Medal Thing") || beside.contains("Dear Thing"), beside);
            assertFalse(panel(menu(Menu.UNKNOWN, title, medals, dear)).contains("Thing"), title);
        }
        settings.set(io.github.maltenn.skyblockultimate.api.setting.Setting.toggle("garden.shops.panel", true), false);
        String shown = panel(menu(Menu.UNKNOWN, "Anita", pumps));
        assertTrue(shown.contains("Prismapump ×4") && !shown.contains("x4"), shown);
        assertTrue(lines(stack, false).contains("Resale 40k · profit +39k"));
    }

    @Test
    void priceModeThresholdAndRefresh() {
        var shop = menu(Menu.UNKNOWN, "Shop", ring);
        game.prices().bazaar("CANDY_RING", 200000, 160000);
        panel(shop);
        assertEquals(62000L, game.session().values().get(BEST_PROFIT).orElseThrow());
        settings.set(PRICE_MODE, "offer");
        assertEquals(101500L, game.session().values().get(BEST_PROFIT).orElseThrow());
        assertEquals(SlotText.GREEN, mark(shop).orElseThrow().textRgb());
        settings.set(MIN_PROFIT, 120000L);
        assertEquals(SlotText.WHITE, mark(shop).orElseThrow().textRgb());
        settings.set(SellMethod.TAX_PERCENT, 0L);
        assertEquals(104000L, game.session().values().get(BEST_PROFIT).orElseThrow());
        game.prices().bazaar("CANDY_RING", 300000, 160000);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertEquals(204000L, game.session().values().get(BEST_PROFIT).orElseThrow());
        assertEquals(1, events.size());
    }

    @Test
    void bitsAndGates() {
        var god = trade("GOD_POTION_2", "God Potion", "1,500 Bits");
        game.prices().bazaar("GOD_POTION_2", 3100000, 3000000);
        assertFalse(panel(menu("community_shop", "Community Shop", god)).contains("Resale"));
        // Coins per Bit is a line of Bits and Booster Cookie (features/everyday, BitsShop).
        assertFalse(lines(god, false).stream().anyMatch(s -> s.startsWith("Resale") || s.startsWith("Per Bits")));
        for (String type : List.of("bazaar", "auction_view", "community_shop")) {
            assertFalse(panel(menu(type, "Shop", ring)).contains("Resale"));
        }
        location("rift");
        assertFalse(panel(menu(Menu.UNKNOWN, "Shop", ring)).contains("Resale"));
        assertFalse(lines(ring, false).stream().anyMatch(s -> s.startsWith("Resale")));
        assertTrue(events.isEmpty());
    }

    @Test
    void closeClearsAll() {
        var shop = menu(Menu.UNKNOWN, "Shop", ring);
        panel(shop);
        assertEquals("Shop", game.session().values().get(NAME).orElseThrow());
        game.kernel().events().post(new MenuChanged(Optional.empty(), shop.menu()));
        for (var key : List.of(NAME, BEST, BEST_PROFIT, PRICED, PROFITABLE, TRADES)) {
            assertTrue(game.session().values().get(key).isEmpty());
        }
        assertTrue(mark(shop).isEmpty());
    }

    @Test
    void togglesAreIndependent() {
        var shop = menu(Menu.UNKNOWN, "Shop", ring);
        settings.set(TOOLTIP, false);
        assertTrue(panel(shop).contains("Resale"));
        assertTrue(mark(shop).isPresent());
        assertFalse(lines(ring, false).stream().anyMatch(s -> s.startsWith("Resale")));
        settings.set(TOOLTIP, true);
        settings.set(SLOT_TEXT, false);
        assertTrue(panel(shop).contains("Resale"));
        assertTrue(mark(shop).isEmpty());
        settings.set(SLOT_TEXT, true);
        settings.set(PANEL, false);
        assertFalse(panel(shop).contains("Resale"));
        assertTrue(mark(shop).isPresent());
        assertTrue(lines(ring, false).contains("Resale 696k · profit +600k"));
    }

    @Test
    void lossesAndMissingPrices() {
        var loss = trade("CANDY_RING", "Ring", "819,456 Coins");
        var shop = menu(Menu.UNKNOWN, "Shop", loss);
        panel(shop);
        assertEquals(SlotDecoration.text("−123k", SlotText.RED), mark(shop).orElseThrow());
        assertEquals(-123456L, game.session().values().get(BEST_PROFIT).orElseThrow());
        assertTrue(events.isEmpty());
        game.prices().name("BOOT", "Old Leather Boot");
        var boot = trade("CANDY_RING", "Ring", "Old Leather Boot");
        assertTrue(lines(boot, false).stream().anyMatch(l -> l.startsWith("Per Old Leather Boot: ")));
        panel(menu(Menu.UNKNOWN, "Shop", boot));
        assertTrue(game.session().values().get(BEST_PROFIT).isEmpty());
        assertTrue(mark(shop).isEmpty());
    }

    @Test
    void tooltip() {
        assertTrue(lines(ring, false).containsAll(List.of("Resale 696k · profit +600k",
                "Per Green Candy: 8.7k · sells 1.2k")));
        assertTrue(lines(ring, true).containsAll(List.of("Green Candy ×80: 96k", "Sells for 696k (NPC)")));
        var copper = trade("CANDY_RING", "Ring", "250 Copper");
        assertTrue(lines(copper, false).contains("Per Copper: 2.8k"));
        assertFalse(lines(copper, false).stream().anyMatch(s -> s.startsWith("Resale")));
        assertTrue(lines(trade("A", "A", "1 Coin"), false).contains("Resale: no price"));
        assertTrue(lines(trade("CANDY_RING", "Ring", "???"), true).contains("Cost not readable"));
    }

    private SkyblockItem candy(int count) {
        return ItemReader.read(Map.of("id", "GREEN_CANDY"), "Green Candy", List.of(), count).orElseThrow();
    }

    @Test
    void profileLineAfterAWarpKeepsTheStock() {
        sacksOff();
        game.warp("mini2B", "hub", "Apple", "11111111-1111-1111-1111-111111111111");
        // The inventory of the new connection is read before the server names the profile.
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("hub");
        game.kernel().events().post(new InventorySnapshot(Map.of(3, candy(160))));
        profile("Apple", "11111111-1111-1111-1111-111111111111");
        assertTrue(lines(ring, false).contains("You can buy 2"), lines(ring, false).toString());

        // Another profile without a new connection has another inventory.
        profile("Pear", "22222222-2222-2222-2222-222222222222");
        assertFalse(lines(ring, false).contains("You can buy 2"));
    }

    private void profile(String name, String id) {
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: " + name), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: " + id), false));
    }

    private void sacksOff() {
        for (String feature : List.of("sack_contents", "sack_pins", "sack_watch", "kits", "clean_out")) {
            settings.set(Setting.toggle("items." + feature + ".enabled", true), false);
        }
    }

    @Test
    void countsWhatIsOnHand() {
        var shop = menu(Menu.UNKNOWN, "Fear Mongerer", ring);
        assertFalse(panel(shop).contains("buy"));
        assertEquals("", mark(shop).orElseThrow().corner().orElse(""));
        game.kernel().events().post(new InventorySnapshot(Map.of(3, candy(50))));
        // Sacks not read yet: too few in the inventory proves nothing.
        assertFalse(lines(ring, false).stream().anyMatch(line -> line.startsWith("Missing")));
        sacksOff();
        game.kernel().features().refresh();
        try (var sacks = game.session().values().publish(SackStock.STOCK)) {
            sacks.set(new SackStock(List.of(new SackStock.Entry("Green Candy", Optional.of("GREEN_CANDY"), 10, true, 0))));
            assertTrue(lines(ring, false).contains("Missing 20 Green Candy"));
            assertTrue(lines(ring, true).contains("Green Candy ×80: 96k · have 60"));
            panel(shop);
            assertEquals(0L, game.session().values().get(AFFORDABLE).orElseThrow());

            // The stack grows while the shop stays open.
            game.services().slotOverlays().playerSlotDecoration(3, Optional.of(candy(160)), SlotSurface.INVENTORY);
            assertTrue(panel(shop).contains("+600k · buy 2"));
            assertEquals("\u2714", mark(shop).orElseThrow().corner().orElseThrow());
            assertTrue(lines(ring, false).contains("You can buy 2"));
            assertEquals(1L, game.session().values().get(AFFORDABLE).orElseThrow());
            settings.set(STOCK, false);
            assertFalse(panel(shop).contains("buy"));
            assertTrue(game.session().values().get(AFFORDABLE).isEmpty());
        }
    }

    /** Balance wording from SkyHanni CurrencyApi.kt; the tickets are icons without a SkyBlock item. */
    private Menu exchange(String balance, String... cost) {
        var lore = new ArrayList<>(List.of("Cost"));
        lore.addAll(List.of(cost));
        lore.addAll(List.of("", "Click to trade!"));
        return new Menu(Menu.UNKNOWN, "Ticket Exchange", Optional.empty(), 54, List.of(
                new MenuItem(11, "paper", Optional.empty(), 1, "Premium Safari Ticket", lore),
                new MenuItem(49, "sign", Optional.empty(), 1, "Your tickets", List.of("- Basic: 1", balance)),
                new MenuItem(60, "paper", Optional.empty(), 1, "Economy Safari Tickets: 99", List.of())));
    }

    private String icon(Menu menu) {
        panel(new MenuContents(Optional.of(menu), List.of()));
        return game.services().tooltips().menuLines(menu, menu.items().getFirst()).stream()
                .map(line -> line.line().text()).reduce("", String::concat);
    }

    @Test
    void safariTicketsAreCountedFromTheShop() {
        var three = exchange("- Economy: 7", "Economy Safari Ticket x2");
        assertEquals("You can buy 3 · have 7", icon(three));
        assertEquals("\u2714", game.services().slotOverlays().menuSlotDecoration(three.items().getFirst(), three)
                .orElseThrow().corner().orElseThrow());
        assertEquals("Missing 2 Economy Safari Tickets · have 1",
                icon(exchange("Economy Safari Tickets: 1", "Economy Safari Ticket x3")));
        assertEquals("Missing 1 Basic Safari Ticket · have 1", icon(exchange("- Economy: 7", "Basic Safari Ticket x2")));
        assertEquals("", icon(exchange("No balance here", "Economy Safari Ticket x2")), "the player's own slots tell nothing");
        assertEquals("", icon(exchange("- Economy: 7", "20 Coins")), "an ordinary icon stays as it is");
        settings.set(STOCK, false);
        assertEquals("", icon(three));
    }

    @Test
    void aCountStandsBesideItsOwnCurrency() {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Purse: 100"))));
        assertEquals("Missing 400 coins", icon(exchange("- Economy: 7", "500 Coins", "Economy Safari Ticket x2")));
        assertEquals("Missing 400 coins, 2 Economy Safari Tickets (have 7)",
                icon(exchange("- Economy: 7", "500 Coins", "Economy Safari Ticket x9")));
        assertEquals("You can buy 2 · have 7 Economy Safari Tickets",
                icon(exchange("- Economy: 7", "50 Coins", "Economy Safari Ticket x2")));
    }

    @Test
    void otherCurrenciesThatAreNoItems() {
        var shop = menu(Menu.UNKNOWN, "Anita", trade("CANDY_RING", "Ring", "Gold medal x2"));
        assertTrue(lines(shop.items().getFirst(), false).stream().noneMatch(line -> line.contains("have")));
        try (var medals = game.session().values().publish(ShopStock.COUNTED.get("gold medal"))) {
            medals.set(4L);
            panel(shop);
            assertTrue(lines(shop.items().getFirst(), false).contains("You can buy 2 · have 4"));
        }
        assertEquals("Missing 10 Pelts · have 65", icon(exchange("Pelts: 65", "75 Pelts")));
        assertEquals("You can buy 2 · have 100", icon(exchange("Your Tokens: 100", "50 Carnival Tokens")));
    }

    @Test
    void npcProfilesSellToTheNpc() {
        game.prices().bazaar("CANDY_RING", 9_000_000, 8_000_000).valuation(Valuation.NPC);
        assertTrue(lines(ring, false).contains("Resale 696k · profit +600k"));
        assertTrue(panel(menu(Menu.UNKNOWN, "Shop", ring)).contains("NPC prices"));
    }
}
