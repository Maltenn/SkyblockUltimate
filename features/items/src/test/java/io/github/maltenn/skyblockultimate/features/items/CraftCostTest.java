package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class CraftCostTest {
    private final CraftCost feature = new CraftCost();
    private static final String KEY = "ENCHANTED_DIAMOND_BLOCK";
    private final SkyblockItem block = stack(KEY, 1);
    private ReplayHarness game;

    @BeforeEach void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().iterator().next();
        var entry = module.features().stream().filter(f -> f.id().equals(Id.of("items.craft_cost")))
                .findFirst().orElseThrow();
        var descriptor = new FeatureDescriptor(entry.id(), entry.scope(), entry.rating(), entry.enabledByDefault(),
                () -> feature, entry.settings());
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new ModuleDescriptor(module.id(), module.dependsOn(), List.of(descriptor)));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
    }

    private static SkyblockItem stack(String key, int count) {
        return ItemReader.read(ItemReader.parseJson("{\"id\":\"" + key + "\"}"), key, List.of(), count).orElseThrow();
    }

    private void update(double sell) {
        game.prices().bazaar("ENCHANTED_DIAMOND", 10, 8).bazaar(KEY, 2000, sell);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
    }

    private void profile(int id) {
        game.warp("mini" + id, "hub", id == 1 ? "Apple" : "Pear", "00000000-0000-0000-0000-00000000000" + id);
    }

    private void menu(Menu menu) {
        game.kernel().events().post(new MenuChanged(Optional.of(menu), Optional.empty()));
    }

    private void diamond(String tier) {
        var icon = new MenuItem(11, "minecraft:diamond", Optional.of("DIAMOND"), 1, "Diamond " + tier, List.of());
        menu(new Menu("collection_category", "Mining Collections", Optional.of("Mining"), 54, List.of(icon)));
    }

    @Test void sameStackReadsProgressAloneAndRestartsProfitQuietly() {
        profile(1);
        var pair = stack(KEY, 2);
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(CraftCost.PROFITABLE, events::add);
        var values = game.session().values();
        update(1800);
        feature.lines(pair, false);
        assertEquals(800, values.get(CraftCost.SAVING).orElseThrow());
        assertEquals(355, values.get(CraftCost.GAIN).orElseThrow());
        diamond("VI");
        var locked = feature.lines(pair, false);
        assertEquals(List.of("Craft cost 3.2k", "Locked · Diamond VII"), locked.stream().map(TooltipLine::text).toList());
        assertEquals(TooltipLine.GRAY, locked.getLast().rgb());
        assertSame(locked, feature.lines(pair, false));
        assertEquals("320× Enchanted Diamond · instant buy", feature.lines(pair, true).getLast().text());
        assertEquals(3200, values.get(CraftCost.LAST).orElseThrow());
        assertTrue(values.get(CraftCost.SAVING).isEmpty());
        assertTrue(values.get(CraftCost.GAIN).isEmpty());
        update(1600);
        feature.lines(pair, false);
        update(1800);
        feature.lines(pair, false);
        diamond("VII");
        var open = feature.lines(pair, false);
        assertEquals("Craft and sell: +355", open.getLast().text());
        assertEquals(800, values.get(CraftCost.SAVING).orElseThrow());
        assertEquals(355, values.get(CraftCost.GAIN).orElseThrow());
        assertTrue(events.isEmpty());
        update(1600);
        feature.lines(pair, false);
        update(1800);
        feature.lines(pair, false);
        assertEquals(1, events.size());
        diamond("VIII");
        assertEquals(open, feature.lines(pair, false));
    }

    @Test void completeCategorySurvivesWarpButDoesNotFollowAnotherProfile() {
        profile(1);
        update(1800);
        var open = feature.lines(block, false);
        category("Mining");
        assertEquals("Locked · Diamond VII", feature.lines(block, false).getLast().text());
        profile(1);
        assertEquals("Locked · Diamond VII", feature.lines(block, false).getLast().text());
        profile(2);
        assertEquals(open, feature.lines(block, false));
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void page(boolean locked) {
        menu(new Menu("unknown", "Enchanted Diamond Block Recipe", Optional.empty(), 54, List.of(
                new MenuItem(10, "item", Optional.of("ENCHANTED_DIAMOND"), 32, "Enchanted Diamond", List.of()),
                new MenuItem(23, "item", Optional.empty(), 1, "Crafting Table", List.of()),
                new MenuItem(25, "item", Optional.of(KEY), 1, "Enchanted Diamond Block", List.of()),
                new MenuItem(32, "item", Optional.empty(), 1, "Supercraft", locked ? List.of("Recipe not unlocked!") : List.of()))));
    }

    @Test void seenPageWinsBothWaysWithShoppingAndRecipeBookOff() {
        profile(1);
        update(1800);
        diamond("VI");
        assertEquals("Locked · Diamond VII", feature.lines(block, false).getLast().text());
        page(false);
        assertTrue(feature.lines(block, false).getFirst().text().contains("saves"));
        diamond("VII");
        page(true);
        assertEquals("Locked", feature.lines(block, false).getLast().text());
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
        assertTrue(feature.lines(block, false).getFirst().text().contains("saves"));
        profile(2);
        assertTrue(feature.lines(block, false).getFirst().text().contains("saves"));
    }

    /** Shopping list off: nobody kept the page's lock up to date, so it stayed after the unlock. */
    @Test void aLevelReachedLaterOpensThePageWithShoppingOff() {
        profile(1);
        update(1800);
        diamond("VI");
        page(true);
        assertEquals("Locked · Diamond VII", feature.lines(block, false).getLast().text());
        game.accept(new Facts.Chat(GameText.of("  COLLECTION LEVEL UP Diamond VI➜VII"), false));
        assertTrue(feature.lines(block, false).getFirst().text().contains("saves"));
        assertEquals(1, feature.lines(block, false).stream().filter(l -> l.text().startsWith("Craft and sell")).count());
    }

    private void category(String name) {
        var back = new MenuItem(49, "minecraft:arrow", Optional.empty(), 1, "Go Back", List.of());
        menu(new Menu("collection_category", name + " Collections", Optional.of(name), 54, List.of(back)));
    }

    @Test void onlyCraftedPartsCountThroughTwoLevelsAndDiamondUnpackingCycle() {
        profile(1);
        game.prices().bazaar("DIAMOND", 1, 1).bazaar("GOLD_BONZO_HEAD", 100, 90)
                .bazaar("DIAMOND_BONZO_HEAD", 10000000, 9000000);
        var head = stack("DIAMOND_BONZO_HEAD", 1);
        diamond("II");
        page(false);
        String reason = "Enchanted Diamond locked · Diamond III";
        assertEquals(reason, feature.lines(block, false).getLast().text());
        assertEquals(reason, feature.lines(head, false).getLast().text());
        assertTrue(game.session().values().get(CraftCost.GAIN).isEmpty());
        game.prices().bazaar("ENCHANTED_DIAMOND", 500, 400);
        game.kernel().settings().set(CraftCost.DEPTH, 2L);
        assertTrue(feature.lines(head, false).getLast().text().startsWith("Craft and sell"));
        game.kernel().settings().set(CraftCost.DEPTH, 3L);
        assertEquals(reason, feature.lines(head, false).getLast().text());
        game.prices().bazaar("ENCHANTED_DIAMOND", 10, 9);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertTrue(feature.lines(head, false).getLast().text().startsWith("Craft and sell"));
        assertTrue(feature.lines(stack("DIAMOND", 1), false).isEmpty());
    }

    @Test void slayerLevelChangesWhileHovered() {
        profile(1);
        var phone = stack("AATROX_BATPHONE", 1);
        for (String key : List.of("ENCHANTED_COBBLESTONE", "ENCHANTED_REDSTONE", "ENCHANTED_IRON"))
            game.prices().bazaar(key, 10, 8);
        game.prices().bazaar("AATROX_BATPHONE", 100000, 90000);
        var unread = feature.lines(phone, false);
        assertTrue(unread.getFirst().text().contains("saves"));
        game.accept(new Facts.Chat(GameText.of("Zombie Slayer LVL 2 - Next LVL in 123,456 XP!"), false));
        assertEquals("Locked · Zombie Slayer 3", feature.lines(phone, false).getLast().text());
        game.accept(new Facts.Chat(GameText.of("LVL UP! ➜ Zombie Slayer LVL 3"), false));
        assertEquals(unread, feature.lines(phone, false));
    }

    @Test void forgeNeedsCollectionAndIronmanShopNeedsNone() {
        profile(1);
        category("Mining");
        game.prices().bazaar("ENCHANTED_TUNGSTEN", 100, 90);
        var forge = feature.lines(stack("REFINED_TUNGSTEN", 1), true);
        assertEquals("Locked · Tungsten III", forge.get(1).text());
        assertTrue(forge.stream().anyMatch(line -> line.text().startsWith("Forge time")));
        game.prices().valuation(Valuation.NPC);
        var gold = feature.lines(stack("ENCHANTED_GOLD", 1), false);
        assertEquals(2, gold.size());
        assertEquals("Locked · Gold Ingot III", gold.getLast().text());
        // The bottle is sold too, but the cheaper quote crafts it.
        var bottle = feature.lines(stack("EXP_BOTTLE", 1), false);
        assertEquals("Locked · Lapis Lazuli II", bottle.getLast().text());
        category("Fishing");
        var bait = feature.lines(stack("MINNOW_BAIT", 1), true);
        assertTrue(bait.stream().anyMatch(line -> line.text().equals("NPC shop")));
        assertFalse(bait.stream().anyMatch(line -> line.text().contains("Locked")));
        // The catalogue lists the locked nine-ice craft before the equally cheap shop.
        var shop = feature.lines(stack("PACKED_ICE", 1), true);
        assertEquals(List.of("Craft cost 9", "NPC shop"), shop.stream().map(TooltipLine::text).toList());
    }

    @Test void sameHoverFollowsQuickForgeAndColeWithoutPriceChanges() {
        var titanium = stack("REFINED_TITANIUM", 1);
        var recipe = game.kernel().services().get(Recipes.class).producing("REFINED_TITANIUM").stream()
                .filter(r -> r.kind() == RecipeKind.FORGE).findFirst().orElseThrow();
        for (var part : recipe.inputs()) game.prices().bazaar(part.key(), 100, 80);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertTrue(feature.lines(titanium, true).stream().anyMatch(line -> line.text().equals("Forge time 12h")));
        game.session().values().publish(ForgeTime.QUICK).set(20L);
        assertTrue(feature.lines(titanium, true).stream().anyMatch(line -> line.text().equals("Forge time 8h 24m")));
        var cole = game.session().values().publish(ForgeTime.MOLTEN);
        cole.set(true);
        assertTrue(feature.lines(titanium, true).stream().anyMatch(line -> line.text().equals("Forge time 6h 18m")));
        cole.clear();
        assertTrue(feature.lines(titanium, true).stream().anyMatch(line -> line.text().equals("Forge time 8h 24m")));
    }

    @Test void incompleteAndAbsentClearValues() {
        assertTrue(feature.lines(block, false).isEmpty());
        update(1800);
        assertFalse(game.services().tooltips().lines(block).isEmpty());
        var values = game.session().values();
        assertEquals(KEY, values.get(CraftCost.ITEM).orElseThrow());
        assertEquals(1600, values.get(CraftCost.LAST).orElseThrow());
        assertEquals(400, values.get(CraftCost.SAVING).orElseThrow());
        assertEquals(177.5, values.get(CraftCost.GAIN).orElseThrow());
        assertTrue(feature.lines(stack("MISSING", 1), false).isEmpty());
        assertTrue(values.get(CraftCost.ITEM).isEmpty());
        assertTrue(values.get(CraftCost.LAST).isEmpty());
        assertTrue(values.get(CraftCost.SAVING).isEmpty());
        assertTrue(values.get(CraftCost.GAIN).isEmpty());
    }

    @Test void stackThresholdTaxAndRepeat() {
        update(1800);
        game.kernel().settings().set(CraftCost.MIN_SAVING, 20L);
        var pair = stack(KEY, 2);
        var lines = feature.lines(pair, false);
        assertEquals("Craft cost 3.2k · saves 800", lines.getFirst().text());
        assertEquals("Craft and sell: +355", lines.getLast().text());
        var shift = feature.lines(pair, true);
        assertTrue(shift.getLast().text().contains("320× Enchanted Diamond · instant buy"));
        assertSame(lines, feature.lines(pair, false));
        assertSame(shift, feature.lines(stack(KEY, 2), true));
        game.kernel().settings().set(CraftCost.MIN_SAVING, 21L);
        update(1610);
        assertEquals(1, feature.lines(pair, false).size());
        assertEquals("Craft cost 3.2k", feature.lines(pair, false).getFirst().text());
        game.kernel().settings().set(PriceTooltips.STACK, false);
        assertEquals("Craft cost 1.6k", feature.lines(pair, false).getFirst().text());
        game.prices().valuation(Valuation.NPC);
        assertTrue(feature.lines(pair, false).isEmpty());
    }

    @Test void auctionFeesAndUnknownSaleBaseline() {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(CraftCost.PROFITABLE, events::add);
        game.prices().bazaar("ENCHANTED_DIAMOND", 10, 8);
        assertEquals(1, feature.lines(block, false).size());
        game.prices().lowestBin(KEY, 3001).cleanBin(KEY, 2001, 2);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.LOWEST_BIN));
        assertEquals("Craft and sell: +380", feature.lines(block, false).getLast().text());
        assertTrue(events.isEmpty());
        game.kernel().settings().set(CraftCost.PROFIT, false);
        assertEquals(1, feature.lines(block, false).size());
        assertTrue(game.session().values().get(CraftCost.GAIN).isEmpty());
    }

    @Test void cheaperFinishedCopyChangesSavingsOnly() {
        game.prices().bazaar("ENCHANTED_DIAMOND", 10, 8).lowestBin(KEY, 2001).cleanBin(KEY, 2001, 2);
        var values = game.session().values();
        feature.lines(block, false);
        assertEquals(401, values.get(CraftCost.SAVING).orElseThrow());
        game.prices().lowestBin(KEY, 1100);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.LOWEST_BIN));
        // Sell bare at 2000 less 20 fees. Production still costs 160 * 10, not 1100.
        var lines = feature.lines(block, false);
        assertEquals("Craft cost 1.6k", lines.getFirst().text());
        assertEquals("Craft and sell: +380", lines.getLast().text());
        assertTrue(values.get(CraftCost.SAVING).isEmpty());
        assertEquals(380, values.get(CraftCost.GAIN).orElseThrow());
    }

    @Test void quietBaselineAndOnlyFreshCrossings() {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(CraftCost.PROFITABLE, events::add);
        update(1800);
        feature.lines(block, false);
        update(1850);
        feature.lines(block, false);
        assertTrue(events.isEmpty());
        update(1630);
        feature.lines(block, false);
        update(1800);
        feature.lines(block, false);
        feature.lines(block, true);
        assertEquals(1, events.size());
        update(1600);
        feature.lines(block, false);
        game.kernel().events().post(new ServerChanged());
        update(1800);
        feature.lines(block, false);
        update(1600);
        feature.lines(block, false);
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "garden", null));
        update(1800);
        feature.lines(block, false);
        assertEquals(1, events.size());
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    @Test void oneDearListingIsNobodysPrice() {
        // All cheap copies are sold and one seller asks 40M for what usually goes for 2M.
        game.prices().bazaar("ENCHANTED_DIAMOND", 10, 8);
        game.prices().lowestBin(KEY, 40_000_000).averageBin(KEY, 2_000_000, 2_000_000);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.LOWEST_BIN));
        assertEquals(2_000_000, CraftCost.usual(game.prices(), KEY).orElse(0));
        String sale = feature.lines(block, false).getLast().text();
        assertEquals("Craft and sell: +2M", sale);
        // A cheap listing is what the next seller has to beat.
        game.prices().lowestBin(KEY, 1_500_000);
        assertEquals(1_500_000, CraftCost.usual(game.prices(), KEY).orElse(0));
    }

    /** The live list calls RAW_FISH:3 Pufferfish: the parts said "Raw Fish:3" and "0× Pumpkin Guts". */
    @Test void partsHaveTheNamesOfTheGame() {
        game.prices().name("RAW_FISH:3", "Pufferfish");
        var parts = List.of(new CraftQuote.Part("RAW_FISH:3", 160, CraftQuote.Route.INSTANT_BUY, 5),
                new CraftQuote.Part("PUMPKIN_GUTS", 0.01, CraftQuote.Route.INSTANT_BUY, 5));
        var quote = new CraftQuote("ENCHANTED_PUFFERFISH", 5, CraftQuote.Route.CRAFT, Optional.empty(), parts, false,
                Optional.empty(), Optional.empty());
        var lines = CraftCostLines.build(quote, 1, 0, 0, 0, id -> ShoppingListBook.name(game.prices(), id), ForgeTime.NORMAL, "").shift();
        assertEquals(List.of("160× Pufferfish · instant buy", "<0.1× Pumpkin Guts · instant buy"),
                lines.stream().skip(1).map(line -> line.text()).toList());
    }
}
