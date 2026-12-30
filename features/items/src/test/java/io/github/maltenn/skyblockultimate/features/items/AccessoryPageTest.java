package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.AccessoryBag.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import io.github.maltenn.skyblockultimate.api.ui.RankedPage;
import io.github.maltenn.skyblockultimate.api.ui.RankedPage.Row;
import io.github.maltenn.skyblockultimate.features.items.AccessorySteps.Way;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;

/** The Bait line (Raw Cod VI, VII and IX open its recipes) and the Nether Artifact, which nobody crafts. */
class AccessoryPageTest {
    private static final String COD = "ENCHANTED_RAW_FISH", TALISMAN = "BAIT_TALISMAN", RING = "BAIT_RING", NETHER = "NETHER_ARTIFACT";
    private static final Map<String, Rarity> TIERS = Map.of(TALISMAN, Rarity.UNCOMMON, RING, Rarity.RARE, "BAIT_ARTIFACT", Rarity.EPIC,
            NETHER, Rarity.EPIC, "RIFT_PRISM", Rarity.RARE, "SHADY_RING", Rarity.UNCOMMON, "CROOKED_ARTIFACT", Rarity.RARE);
    private static final ItemUpgrades ITEMS = new ItemUpgrades() {
        public List<List<UpgradeCost>> starCosts(String id) { return List.of(); }
        public Optional<Prestige> prestige(String id) { return Optional.empty(); }
        public Optional<String> previousTier(String id) { return Optional.empty(); }
        public Optional<CatalogFacts> facts(String id) {
            return TIERS.containsKey(id) ? Optional.of(new CatalogFacts("ACCESSORY", Optional.of(TIERS.get(id)), Optional.empty(), false,
                    Optional.of(true))) : Optional.empty();
        }
    };

    private final FixedPrices prices = new FixedPrices();
    private PlayerProgress progress = cod(9, 1_000_000);
    private Slots slots = new Slots(1, 10);
    private long purse = 1_000_000;
    private Map<String, Long> sacks = Map.of();
    private AccessorySteps steps;

    private static PlayerProgress cod(int tier, long amount) {
        return new PlayerProgress(Map.of("Raw Cod", new PlayerProgress.Collection(tier, amount)), Set.of("Fishing"), Map.of());
    }

    private AccessoryPage page(List<Owned> owned, Missing... missing) {
        var book = new AccessoryBook();
        book.put(new Page(owned, List.of(missing), Optional.of(slots), 1, 1, ""), 10);
        var routes = new AccessoryRoutes(prices, AccessoryFixture.recipes(), ITEMS, progress, OptionalLong.empty(), 125, .01);
        steps = new AccessorySteps(book, routes, prices, ITEMS, true);
        return AccessoryPages.page(book, steps, prices, ITEMS, purse, 600, sacks);
    }

    private static Owned talisman(boolean recomb) {
        return new Owned(10, TALISMAN, Optional.of(recomb ? Rarity.RARE : Rarity.UNCOMMON), recomb, recomb ? 8 : 5, false, "Next: Bait Ring");
    }

    private static Row row(AccessoryPage page, int tab, String id) {
        return page.rows(tab).stream().filter(row -> row.id().equals(id)).findFirst()
                .orElseThrow(() -> new AssertionError(id + " is not in " + page.rows(tab).stream().map(Row::id).toList()));
    }

    private static List<String> details(AccessoryPage page, String id) { return AccessoryPages.text(page.details(id)); }

    private static String main(AccessoryPage page, String id) {
        return page.actions(id).stream().filter(RankedPage.Action::main).findFirst()
                .flatMap(RankedPage.Action::command).map(MenuButtons.MenuButton::command).orElse("");
    }

    @Test void craftingWinsWhenItsPartsAreCheaper() {
        prices.bazaar(COD, 1_000, 900).lowestBin(RING, 400_000);
        var page = page(List.of(talisman(false)));
        var ring = row(page, AccessoryPage.BEST, RING);
        assertEquals("+3 AP", ring.gain());
        assertEquals("128k · 42.7k/AP", ring.price());
        assertEquals("Craft · saves 272k", ring.note());
        assertEquals("With your purse: +3 AP for 128k", ring.group());
        var details = details(page, RING);
        assertTrue(details.containsAll(List.of("Your AP : 600 to 603", "Buy, Auction House : 400k", "Craft : 128k",
                "Crafting saves 272k", "Raw Cod VII : Done")), details.toString());
        assertTrue(details.stream().anyMatch(line -> line.startsWith("128× ") && line.endsWith(": 128k")), details.toString());
        assertEquals("viewrecipe BAIT_RING", main(page, RING));
    }

    @Test void buyingWinsWhenItIsCheaper() {
        prices.bazaar(COD, 5_000, 900).lowestBin(RING, 400_000);
        var page = page(List.of(talisman(false)));
        assertEquals("Auction House", row(page, AccessoryPage.BEST, RING).note());
        assertTrue(details(page, RING).contains("Buying saves 240k"));
        assertTrue(details(page, RING).contains("To craft it instead"));
        assertEquals("ahs Bait Ring", main(page, RING));
    }

    @Test void aLockedRecipeIsBoughtAndSaysWhatOpensTheCheaperWay() {
        progress = cod(6, 2_000);
        prices.bazaar(COD, 1_000, 900).lowestBin(RING, 400_000);
        var page = page(List.of(talisman(false)));
        assertEquals("400k · 133.3k/AP", row(page, AccessoryPage.BEST, RING).price());
        var details = details(page, RING);
        assertTrue(details.contains("Cheaper once unlocked"), details.toString());
        assertTrue(details.stream().anyMatch(line -> line.matches("Raw Cod VII : 2k of 2.5k")), details.toString());
    }

    @Test void nothingToBuyAndALockedRecipeIsUnlockedFirst() {
        progress = cod(6, 2_000);
        prices.bazaar(COD, 1_000, 900);
        var row = row(page(List.of(talisman(false))), AccessoryPage.BEST, RING);
        assertEquals("Unlock first", row.group());
        assertEquals(RankedPage.State.MISSING, row.state());
        assertTrue(row.note().startsWith("Raw Cod VII · 2k of"), row.note());
    }

    @Test void anUnreadCollectionIsAQuestionNotAPromise() {
        progress = PlayerProgress.NONE;
        prices.bazaar(COD, 1_000, 900);
        var page = page(List.of(talisman(false)));
        var row = row(page, AccessoryPage.BEST, RING);
        assertEquals("Check Raw Cod VII", row.note());
        assertTrue(row.group().contains("up to +"), row.group());
        assertEquals(List.of("Open the Fishing Collections to check what you unlocked"), AccessoryPages.text(page.summary()));
    }

    @Test void theRecombobulatorStaysOnlyWhenCrafting() {
        prices.bazaar(COD, 1_000, 900).lowestBin(RING, 100);
        page(List.of(talisman(true)));
        var step = steps.ranked.getFirst();
        assertEquals(Way.CRAFT, step.way(), "a plain ring has the power this talisman already has");
        assertEquals(4, step.gain());
        assertTrue(step.target().recomb());
    }

    @Test void aFullBagPutsUpgradesFirstAndSaysHowToMakeRoom() {
        slots = new Slots(10, 10);
        prices.bazaar(COD, 1_000, 900).lowestBin(NETHER, 1_200);
        var page = page(List.of(talisman(false)), new Missing(11, "Nether Artifact", NETHER, "", "Buy it"));
        var rows = page.rows(AccessoryPage.BEST);
        assertEquals(RING, rows.getFirst().id());
        assertEquals("Needs a slot in your bag", row(page, AccessoryPage.BEST, "room").group());
        assertEquals("Needs a slot in your bag", row(page, AccessoryPage.BEST, NETHER).group());
        assertTrue(details(page, "room").contains("Jacobus, each upgrade : +2"));
        assertEquals("sbu area Jacobus", main(page, "room"));
    }

    @Test void aRecombobulatorForANewPieceSharesItsRow() {
        prices.lowestBin(NETHER, 12_000).bazaar(AccessoryAdvice.RECOMBOBULATOR, 1_000, 900);
        purse = 20_000;
        var page = page(List.of(), new Missing(11, "Nether Artifact", NETHER, "", "Buy it"));
        assertEquals(List.of(NETHER), page.rows(AccessoryPage.BEST).stream().map(Row::id).toList());
        assertEquals("Auction House · then recomb +4", page.rows(AccessoryPage.BEST).getFirst().note());
        assertEquals("With your purse: +16 AP for 13k", page.rows(AccessoryPage.BEST).getFirst().group());
        assertTrue(details(page, NETHER).stream().anyMatch(line -> line.contains("Recombobulate it")));
    }

    @Test void severalRecombobulatorsOfOneKindAreOneRow() {
        prices.bazaar(AccessoryAdvice.RECOMBOBULATOR, 4_000, 900);
        var owned = new ArrayList<Owned>();
        for (String id : List.of(NETHER, "EPIC_ONE", "EPIC_TWO")) {
            owned.add(new Owned(10 + owned.size(), id, Optional.of(Rarity.EPIC), false, 12, false, ""));
        }
        var row = page(owned).rows(AccessoryPage.BEST).getFirst();
        assertEquals("Recombobulate 3 accessories", row.name());
        assertEquals("+12 AP", row.gain());
        assertEquals("12k · 1k/AP", row.price());
    }

    @Test void withoutAMarketTheHeldMaterialsDecide() {
        prices.valuation(Valuation.NPC);
        sacks = Map.of(COD, 128L);
        var page = page(List.of(talisman(false)));
        var ring = row(page, AccessoryPage.BEST, RING);
        assertEquals("You have everything for it", ring.group());
        assertEquals("Craft · you have it all", ring.note());
        assertTrue(details(page, RING).contains("Still to buy : Nothing"));
        sacks = Map.of(COD, 100L);
        page = page(List.of(talisman(false)));
        assertEquals("Gather the materials", row(page, AccessoryPage.BEST, RING).group());
        assertTrue(details(page, RING).stream().anyMatch(line -> line.endsWith("have 100 · missing")), details(page, RING).toString());
        assertEquals("viewrecipe BAIT_RING", main(page, RING));
    }

    /** A shop takes the ring and 2M coins. */
    @Test void coinsForTheShopAreAMaterialToo() {
        prices.valuation(Valuation.NPC);
        var ring = new Owned(10, "SHADY_RING", Optional.of(Rarity.UNCOMMON), false, 5, false, "Next: Crooked Artifact");
        var page = page(List.of(ring));
        var row = row(page, AccessoryPage.BEST, "CROOKED_ARTIFACT");
        assertEquals("Save up for", row.group());
        assertEquals("Trade · 2M coins", row.note());
        assertTrue(details(page, "CROOKED_ARTIFACT").contains("Coins : 1M of 2M"), details(page, "CROOKED_ARTIFACT").toString());
        purse = 2_000_000;
        row = row(page(List.of(ring)), AccessoryPage.BEST, "CROOKED_ARTIFACT");
        assertEquals("You have everything for it", row.group());
        assertEquals("Trade · you have it all", row.note());
    }

    @Test void whatNoCoinsBuyStandsUnderToEarn() {
        var page = page(List.of(), new Missing(11, "Rift Prism", "RIFT_PRISM", "", "Found in The Rift."));
        assertEquals(List.of(), page.rows(AccessoryPage.BEST));
        var row = page.rows(AccessoryPage.EARN).getFirst();
        assertEquals("Found in The Rift", row.note());
        assertEquals(List.of("Wiki"), page.actions(row.id()).stream().map(RankedPage.Action::label).toList());
        assertTrue(details(page, row.id()).contains("Found in The Rift."));
    }

    @Test void theMostGoesToTheLastTierAtOnce() {
        prices.bazaar(COD, 1_000, 900).lowestBin("BAIT_ARTIFACT", 9e6).lowestBin(RING, 400_000);
        var page = page(List.of(talisman(false)));
        var row = page.rows(AccessoryPage.MOST).getFirst();
        assertEquals("most:BAIT_ARTIFACT", row.id());
        assertEquals("+7 AP", row.gain());
    }

    @Test void aDearListingSaysTheUsualPrice() {
        prices.lowestBin(NETHER, 90_000).averageBin(NETHER, 50_000, 50_000);
        var page = page(List.of(), new Missing(11, "Nether Artifact", NETHER, "", "Buy it"));
        assertTrue(details(page, NETHER).contains("Usual price : 50k"));
    }

    @Test void beforeTheBagWasOpened() {
        var page = AccessoryPages.page(new AccessoryBook(), null, prices, ITEMS, 1, 1, Map.of());
        for (int tab = 0; tab < 3; tab++) assertEquals(List.of(), page.rows(tab));
        assertEquals("Open your Accessory Bag once", page.nothing(0));
        assertEquals(List.of(), page.summary());
    }

    /** A button "To Sirih" must lead somewhere. */
    @Test void everySellerOfAnAccessoryIsAPlace() throws Exception {
        var places = Files.readString(Path.of("../world/src/main/resources/data/world/area_places.csv"));
        var recipes = new io.github.maltenn.skyblockultimate.core.item.RecipeRegistry(Runnable::run);
        recipes.loadBundled();
        var lost = new TreeSet<String>();
        for (var recipe : recipes.byKind(RecipeKind.NPC_SHOP)) {
            String id = recipe.outputs().getFirst().key();
            if (AccessoryChains.bundled().family(id).size() < 2 && !id.matches(".*(TALISMAN|RING|ARTIFACT|RELIC|CHARM|ORB)$")) continue;
            String shop = AccessoryRoutes.shop(recipe);
            if (!shop.equals("Shop") && MuseumPanel.leads(shop) && !places.contains(shop)) lost.add(shop);
        }
        for (String name : List.of("Jacobus", "Elizabeth")) if (!places.contains(name)) lost.add(name);
        assertEquals(Set.of(), lost);
    }

    @Test
    void theHighestTierOfEachNeedStandsForAll() {
        var needs = java.util.List.of(need("Raw Cod VI"), need("Raw Cod IX"), need("Zombie Slayer 5"), need("Raw Cod VII"), need("Zombie Slayer 4"));
        assertEquals(java.util.List.of("Raw Cod IX", "Zombie Slayer 5"),
                AccessoryNeed.highest(needs).stream().map(AccessoryNeed::text).toList());
    }

    private static AccessoryNeed need(String text) {
        return new AccessoryNeed(text, AccessoryNeed.State.UNKNOWN, "", -1);
    }
}
