package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.CleanRules.Group.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.estimate.UpgradeValue;
import io.github.maltenn.skyblockultimate.api.item.IslandChestStock;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.MuseumEntry;
import io.github.maltenn.skyblockultimate.api.item.Prestige;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.UpgradeCost;
import io.github.maltenn.skyblockultimate.api.price.SaleFees;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.features.items.CleanRules.Group;
import io.github.maltenn.skyblockultimate.features.items.CleanRules.Said;
import io.github.maltenn.skyblockultimate.features.items.CleanRules.Verdict;
import io.github.maltenn.skyblockultimate.features.items.CleanStock.Held;
import io.github.maltenn.skyblockultimate.features.items.CleanStock.Spot;
import io.github.maltenn.skyblockultimate.features.items.KitFinder.Place;
import io.github.maltenn.skyblockultimate.features.items.StoragePlaces.Kind;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/** A wrong "sell" costs gear: every case here is one a list sorted by price alone would get wrong. */
class CleanRulesTest {
    private final FixedPrices prices = new FixedPrices();
    private final Map<String, Said> said = new HashMap<>();
    private final Map<String, Long> used = new HashMap<>();
    private final Map<String, String> reserved = new HashMap<>();
    private final Set<String> salvageable = new LinkedHashSet<>();
    private Set<String> bag;
    private boolean coop;
    private ItemUpgrades.Binding binding;
    private int played = 20;
    private MuseumNeeds needs;
    private static final long MIN_GAIN = 5;

    private final ItemUpgrades upgrades = new ItemUpgrades() {
        @Override public List<List<UpgradeCost>> starCosts(String id) { return List.of(); }
        @Override public Optional<Prestige> prestige(String id) { return Optional.empty(); }
        @Override public Optional<String> previousTier(String id) { return Optional.empty(); }
        @Override public Optional<Binding> soulbound(String id) { return Optional.ofNullable(binding); }
        @Override public boolean salvageable(String id) { return salvageable.contains(id); }
        @Override public Optional<Boolean> auctionable(String id) { return id.equals("NO_AUCTION") ? Optional.of(false) : Optional.empty(); }
        @Override public OptionalInt defaultColor(String id) { return id.startsWith("FAIRY") || !id.endsWith("_BOOTS") ? OptionalInt.empty() : OptionalInt.of(0x112233); }
    };

    private static SkyblockItem item(String id, String type, int stars, boolean recomb, Map<String, Object> more, String... lore) {
        return new SkyblockItem(id, Optional.empty(), id.toLowerCase().replace('_', ' '), List.of(lore), 1, Optional.of(Rarity.EPIC), type, recomb,
                Optional.empty(), stars, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), more);
    }

    private static Spot in(Kind kind, String where, long count) {
        return new Spot(new Place(kind == null ? "Backpack 3" : kind.label, Optional.empty(), 0, null, null, false), kind, where, count, 1);
    }

    private static Held gear(SkyblockItem item, String print, Spot... spots) {
        return new Held("own:" + print, item.id(), item.id(), Optional.of(print), item, Optional.of(item), false,
                spots.length == 0 ? List.of(in(null, "", 1)) : List.of(spots));
    }

    private static Held plain(String id, String type, String... lore) { return gear(item(id, type, 0, false, Map.of(), lore), id); }

    private static Held stack(String id, long count, String... lore) {
        return new Held("all:" + id, id, id, Optional.empty(), item(id, "", 0, false, Map.of(), lore), Optional.empty(), false,
                List.of(in(null, "", count)));
    }

    private Held chestSword(double extra, boolean bound) {
        var entry = new IslandChestStock.Entry("A", "Sword", 1, -1, "A", Optional.of("copy"), bound, new UpgradeValue(extra, 0));
        var spot = new Spot(in(Kind.CHESTS, "", 1).place(), Kind.CHESTS, "", 1, 1, entry);
        return new Held("own:copy", "A", "A", entry.fingerprint(), item("A", "", 0, false, Map.of()),
                Optional.empty(), bound, List.of(spot));
    }

    @Test void chestSaleIncludesOnlyThisCopiesUpgrades() {
        firm("A", 2000000);
        var bare = judge(chestSword(0, false));
        var upgraded = judge(chestSword(1000000, false));
        assertTrue(upgraded.coins() > bare.coins() + 900000);
        is(CHECK, "Upgraded", upgraded);
        is(KEEP, "Soulbound", judge(chestSword(1000000, true)));
        coop = true;
        is(CHECK, "May be a partner's", judge(chestSword(1000000, false)));
    }

    private FixedPrices firm(String id, double price) {
        return prices.lowestBin(id, price).averageBin(id, price, price).cleanBin(id, price, 12);
    }

    private Verdict judge(Held held, Held... others) {
        var all = new ArrayList<>(List.of(held));
        all.addAll(Arrays.asList(others));
        return rules(all).judge(held);
    }

    private CleanRules rules(List<Held> all) {
        return new CleanRules(new CleanRules.Known(prices, upgrades, new SaleFees(true, 0.0125, 0.01), MIN_GAIN,
                new SalvageVerdict.Rules(50, 100_000, true, true), 1_000_000, needs, bag, coop,
                held -> Optional.ofNullable(said.get(held.row())), held -> Optional.ofNullable(reserved.get(held.id())),
                held -> new CleanDays.Age(played, held.print().map(used::get))), all);
    }

    private void is(Group group, String reason, Verdict verdict) {
        assertEquals(group + ": " + reason, verdict.group() + ": " + verdict.reason());
    }

    @Test
    void onlyPlainSparePiecesWithABetterCertainReturnGoToTheAltar() {
        String id = "ENDER_GAUNTLET";
        var piece = plain(id, "GAUNTLET");
        prices.npc(id, 5000);
        assertEquals(KEEP, judge(piece).group());
        prices.bazaar("ESSENCE_DRAGON", 8000, 4000);
        assertEquals(ALTAR, judge(piece).group());
        assertEquals(11850, judge(piece).coins());
        assertEquals(KEEP, judge(gear(piece.words(), "worn", in(Kind.CARRIED, "Worn", 1))).group());
        said.put(piece.row(), Said.KEEP);
        assertEquals(KEEP, judge(piece).group());
        said.put(piece.row(), Said.SPARE);
        assertNotEquals(ALTAR, judge(gear(item(id, "GAUNTLET", 1, false, Map.of()), id)).group());
        assertNotEquals(ALTAR, judge(gear(item(id, "GAUNTLET", 0, false, Map.of("edition", 1)), id)).group());
        binding = ItemUpgrades.Binding.SOLO;
        assertEquals(KEEP, judge(piece).group());
        binding = ItemUpgrades.Binding.COOP;
        assertEquals(ALTAR, judge(piece).group());
        var entry = new MuseumEntry(id, "ARMOR", "NOVICE", 5, Optional.empty(), Optional.empty(), List.of(), false, false);
        needs = new MuseumNeeds(Set.of(id), new MuseumChains(List.of(entry)));
        assertEquals(DONATE, judge(piece).group());
        needs = null;
        binding = null;
        prices.bazaar("ESSENCE_DRAGON", 8000, 1680); // Above the NPC before tax only.
        assertEquals(KEEP, judge(piece).group());
        prices.bazaar("ESSENCE_DRAGON", 8000, 4000).valuation(Valuation.NPC);
        assertEquals(KEEP, judge(piece).group());
    }

    @Test
    void comparesWithTheNetListingAndProtectsWeakPrices() {
        prices.bazaar("ESSENCE_DRAGON", 5000, 4000);
        firm("WISE_DRAGON_HELMET", 500000);
        is(CHECK, "For mage", judge(plain("WISE_DRAGON_HELMET", "HELMET")));
        firm("OLD_DRAGON_HELMET", 500000);
        assertEquals(LIST, judge(plain("OLD_DRAGON_HELMET", "HELMET")).group());
        firm("END_STONE_BOW", 11900);
        assertEquals(ALTAR, judge(plain("END_STONE_BOW", "BOW")).group());
        prices.lowestBin("OBSIDIAN_CHESTPLATE", 5000);
        assertEquals(CHECK, judge(plain("OBSIDIAN_CHESTPLATE", "CHESTPLATE")).group());
        firm("OBSIDIAN_CHESTPLATE", 5000);
        assertEquals(ALTAR, judge(plain("OBSIDIAN_CHESTPLATE", "CHESTPLATE")).group());
    }

    @Test
    void aPlainPieceNobodyUsedForLongIsListedAtWhatIsLeft() {
        firm("ASPECT_OF_THE_END", 2_000_000);
        var sword = plain("ASPECT_OF_THE_END", "SWORD");
        var verdict = judge(sword);
        is(LIST, "Not used in 20 days of playing", verdict);
        assertTrue(verdict.coins() > 1_900_000 && verdict.coins() < 2_000_000, "after fees: " + verdict.coins());
        played = 3;
        is(CHECK, "No use seen yet", judge(sword));
        used.put("ASPECT_OF_THE_END", 4L);
        is(KEEP, "Last used 4 days of playing ago", judge(sword));
        used.put("ASPECT_OF_THE_END", 90L);
        played = 60;
        is(LIST, "Not used in 60 days of playing", judge(sword));
    }

    @Test
    void aSecondWeaponIsASwapAndNotACopy() {
        firm("ASPECT_OF_THE_DRAGON", 900_000_000);
        played = 2;
        is(CHECK, "No use seen yet", judge(gear(item("ASPECT_OF_THE_DRAGON", "SWORD", 0, false, Map.of()), "a"),
                gear(item("ASPECT_OF_THE_DRAGON", "SWORD", 0, false, Map.of()), "b")));
    }

    @Test
    void aSpareHelmetGoesAndOneStays() {
        firm("SUPERIOR_DRAGON_HELMET", 6_000_000);
        played = 2;
        var first = gear(item("SUPERIOR_DRAGON_HELMET", "HELMET", 0, false, Map.of()), "a");
        var second = gear(item("SUPERIOR_DRAGON_HELMET", "HELMET", 0, false, Map.of()), "b");
        var rules = rules(List.of(first, second));
        assertEquals(1, List.of(first, second).stream().filter(held -> rules.judge(held).group() == LIST).count());
        // The worn one is the one that stays, wherever it stands in the list.
        var worn = gear(item("SUPERIOR_DRAGON_HELMET", "HELMET", 0, false, Map.of()), "c", in(Kind.CARRIED, "Worn", 1));
        is(LIST, "You have another one", judge(first, worn));
        is(KEEP, "Worn", judge(worn, first));
        // The player lets go of the other one: this one stays then.
        said.put("own:b", Said.SPARE);
        assertEquals(CHECK, judge(first, second).group());
    }

    @Test
    void aDungeonSetForAnotherClassStays() {
        var parts = new ArrayList<Held>();
        for (String part : List.of("HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS")) {
            firm("STORM_" + part, 20_000_000);
            parts.add(plain("STORM_" + part, part));
        }
        for (var part : parts) is(CHECK, "Part of a set you have", rules(parts).judge(part));
        // One lone piece is no set.
        assertEquals(LIST, judge(parts.getFirst()).group());
        // Two in the backpack, the others in a wardrobe set.
        var there = new Held("own:w", "STORM_BOOTS", "STORM_BOOTS", Optional.of("w"), item("STORM_BOOTS", "", 0, false, Map.of()),
                Optional.empty(), false, List.of(in(Kind.WARDROBE, "Set 3", 1)));
        is(CHECK, "Part of a set you have", judge(parts.get(0), parts.get(1), there));
        is(KEEP, "In wardrobe set 3", judge(there));
    }

    @Test
    void magicFindAndFarmingGearStays() {
        firm("LUCKY_HELMET", 9_000_000);
        firm("CROP_HELMET", 9_000_000);
        firm("SEA_HELMET", 9_000_000);
        is(CHECK, "Has Magic Find", judge(plain("LUCKY_HELMET", "HELMET", "Defense: +50", "Magic Find: +10%")));
        is(CHECK, "For farming", judge(plain("CROP_HELMET", "HELMET", "Defense: +50", "Farming Fortune: +30")));
        is(CHECK, "For fishing", judge(plain("SEA_HELMET", "HELMET", "Defense: +50", "Sea Creature Chance: +3%")));
    }

    @Test
    void whatWasPutIntoGearIsNeverSoldOnTheQuiet() {
        firm("LIVID_DAGGER", 8_000_000);
        is(CHECK, "Upgraded: 5 stars", judge(gear(item("LIVID_DAGGER", "SWORD", 5, false, Map.of()), "a")));
        is(CHECK, "Upgraded: 1 star", judge(gear(item("LIVID_DAGGER", "SWORD", 1, false, Map.of()), "a")));
        is(CHECK, "Upgraded: recombobulated", judge(gear(item("LIVID_DAGGER", "SWORD", 0, true, Map.of()), "a")));
        var enchanted = new SkyblockItem("LIVID_DAGGER", Optional.empty(), "Livid Dagger", List.of(), 1, Optional.of(Rarity.LEGENDARY), "SWORD",
                false, Optional.of("fabled"), 0, 10, false, Map.of("sharpness", 6), Map.of(), List.of(), Optional.empty(), Map.of());
        is(CHECK, "Upgraded", judge(gear(enchanted, "a")));
        // In a page that was read before upgrades were noted.
        var old = new Held("own:a", "LIVID_DAGGER", "LIVID_DAGGER", Optional.of("a"), item("LIVID_DAGGER", "SWORD", 0, false, Map.of()),
                Optional.empty(), false, List.of(in(null, "", 1)));
        is(CHECK, "Open Backpack 3 once more", judge(old));
        said.put("own:a", Said.SPARE);
        assertEquals(CHECK, judge(old).group(), "even then: its price is not known");
        assertEquals(LIST, judge(gear(enchanted, "a")).group(), "the player decides");
    }

    @Test
    void collectiblesAndEventItemsStay() {
        for (String id : List.of("SPOOKY_PIE_BLADE", "DAEDALUS_AXE", "PARTY_HAT_CRAB", "FANCY_BOOTS", "FAIRY_BOOTS", "SKINNY_HELMET")) firm(id, 5_000_000);
        prices.lowestBin("NEW_YEAR_CAKE", 4_000_000).lowestBin("DCTR_SPACE_HELM", 1e9);
        is(CHECK, "A collector's item", judge(stack("NEW_YEAR_CAKE", 1, "An old cake")));
        is(CHECK, "A collector's item", judge(gear(item("DCTR_SPACE_HELM", "HELMET", 0, false, Map.of("edition", 12)), "x")));
        is(CHECK, "For an event", judge(plain("DAEDALUS_AXE", "SWORD")));
        is(CHECK, "For an event", judge(plain("PARTY_HAT_CRAB", "HELMET")));
        is(CHECK, "Unusual color", judge(gear(item("FANCY_BOOTS", "BOOTS", 0, false, Map.of("dyed_color", 0xABCDEF)), "x")));
        assertEquals(LIST, judge(gear(item("FANCY_BOOTS", "BOOTS", 0, false, Map.of("dyed_color", 0x112233)), "x")).group());
        is(CHECK, "Dyed or with a skin", judge(gear(item("SKINNY_HELMET", "HELMET", 0, false, Map.of("skin", "SOME_SKIN")), "x")));
    }

    @Test
    void aPriceOnOneListingIsNoPrice() {
        prices.lowestBin("ODD_SWORD", 80_000_000).cleanBin("ODD_SWORD", 80_000_000, 1);
        is(CHECK, "Hardly any for sale", judge(plain("ODD_SWORD", "SWORD")));
        prices.averageBin("ODD_SWORD", 9_000_000, 9_000_000);
        is(CHECK, "Price far above usual", judge(plain("ODD_SWORD", "SWORD")));
        firm("ODD_SWORD", 9_000_000);
        assertEquals(LIST, judge(plain("ODD_SWORD", "SWORD")).group());
        is(KEEP, "No price known", judge(plain("NEVER_SEEN", "SWORD")));
        firm("NO_AUCTION", 5_000_000);
        is(KEEP, "Can't be auctioned", judge(plain("NO_AUCTION", "SWORD")));
    }

    @Test
    void whatIsPromisedOrBoundStays() {
        firm("ASPECT_OF_THE_END", 2_000_000);
        var sword = plain("ASPECT_OF_THE_END", "SWORD");
        reserved.put("ASPECT_OF_THE_END", "In your kit zealots");
        is(KEEP, "In your kit zealots", judge(sword));
        said.put(sword.row(), Said.SPARE);
        is(KEEP, "In your kit zealots", judge(sword));
        reserved.clear();
        is(LIST, "You don't need it", judge(sword));
        said.put(sword.row(), Said.KEEP);
        is(KEEP, "You keep it", judge(sword));
        said.clear();
        var bound = new Held("own:b", "ASPECT_OF_THE_END", "ASPECT_OF_THE_END", Optional.of("b"), sword.words(), sword.item(), true, sword.spots());
        is(KEEP, "Soulbound", judge(bound));
        is(KEEP, "With you", judge(gear(sword.words(), "c", in(Kind.CARRIED, "Inventory", 1))));
    }

    @Test
    void theMuseumComesBeforeACheapSale() {
        var entry = new MuseumEntry("ASPECT_OF_THE_END", "WEAPONS", "NOVICE", 5, Optional.empty(), Optional.empty(), List.of(), false, false);
        needs = new MuseumNeeds(Set.of("ASPECT_OF_THE_END"), new MuseumChains(List.of(entry)));
        firm("ASPECT_OF_THE_END", 200_000);
        var verdict = judge(plain("ASPECT_OF_THE_END", "SWORD"));
        is(DONATE, "Missing in your Museum", verdict);
        assertEquals("+5 XP", verdict.facts().getFirst()[1]);
        assertEquals(0, verdict.coins(), "it brings no coins, so it is in no total");
        firm("ASPECT_OF_THE_END", 40_000_000);
        var dear = judge(plain("ASPECT_OF_THE_END", "SWORD"));
        assertEquals(LIST, dear.group());
        assertTrue(dear.facts().stream().anyMatch(fact -> fact[0].equals("Museum")));
        firm("ASPECT_OF_THE_END", 200_000);
        assertEquals(CHECK, judge(gear(item("ASPECT_OF_THE_END", "SWORD", 5, false, Map.of()), "s")).group(), "not a starred one");
    }

    @Test
    void aSetGoesToTheMuseumOnlyWhole() {
        var pieces = List.of("FARM_HELMET", "FARM_BOOTS");
        needs = new MuseumNeeds(Set.copyOf(pieces), new MuseumChains(pieces.stream().map(id ->
                new MuseumEntry(id, "FARMING", "NOVICE", 3, Optional.of("FARM"), Optional.empty(), List.of(), false, false)).toList()));
        pieces.forEach(id -> firm(id, 50_000));
        assertNotEquals(DONATE, judge(plain("FARM_HELMET", "HELMET")).group());
        assertEquals("+3 XP for the set", judge(plain("FARM_HELMET", "HELMET"), plain("FARM_BOOTS", "BOOTS")).facts().getFirst()[1]);
        var worn = gear(item("FARM_BOOTS", "BOOTS", 0, false, Map.of()), "w", in(Kind.CARRIED, "Worn", 1));
        assertNotEquals(DONATE, judge(plain("FARM_HELMET", "HELMET"), worn).group());
    }

    @Test
    void theMuseumNeverTakesWhatNobodyPrices() {
        var entry = new MuseumEntry("ASPECT_OF_THE_END", "WEAPONS", "NOVICE", 5, Optional.empty(), Optional.empty(), List.of(), false, false);
        needs = new MuseumNeeds(Set.of("ASPECT_OF_THE_END"), new MuseumChains(List.of(entry)));
        // Prices still load, or nobody sells one: donating makes it soulbound for good.
        is(CHECK, "Museum misses it, price not known", judge(plain("ASPECT_OF_THE_END", "SWORD")));
        prices.valuation(Valuation.NPC);
        assertEquals(DONATE, judge(plain("ASPECT_OF_THE_END", "SWORD")).group(), "an Ironman sells it to nobody");
    }

    @Test
    void theMuseumTakesOneOfTwo() {
        var entry = new MuseumEntry("ASPECT_OF_THE_END", "WEAPONS", "NOVICE", 5, Optional.empty(), Optional.empty(), List.of(), false, false);
        needs = new MuseumNeeds(Set.of("ASPECT_OF_THE_END"), new MuseumChains(List.of(entry)));
        firm("ASPECT_OF_THE_END", 200_000);
        var sword = item("ASPECT_OF_THE_END", "SWORD", 0, false, Map.of());
        var one = gear(sword, "a");
        var two = gear(sword, "b");
        assertEquals(DONATE, judge(one, two).group());
        assertEquals(LIST, rules(List.of(one, two)).judge(two).group());
        var bound = new Held("own:c", two.key(), two.icon(), Optional.of("c"), sword, Optional.of(sword), true, two.spots());
        var both = rules(List.of(one, bound));
        assertEquals(DONATE, both.judge(bound).group(), "the one nobody can sell goes there");
        assertEquals(LIST, both.judge(one).group());
    }

    @Test
    void aSetIsAsDearAsAllItsPieces() {
        var pieces = List.of("FARM_HELMET", "FARM_BOOTS");
        needs = new MuseumNeeds(Set.copyOf(pieces), new MuseumChains(pieces.stream().map(id ->
                new MuseumEntry(id, "FARMING", "NOVICE", 3, Optional.of("FARM"), Optional.empty(), List.of(), false, false)).toList()));
        pieces.forEach(id -> firm(id, 600_000));
        assertEquals(LIST, judge(plain("FARM_HELMET", "HELMET"), plain("FARM_BOOTS", "BOOTS")).group(), "1.2M together");
        pieces.forEach(id -> firm(id, 50_000));
        var rare = gear(item("FARM_BOOTS", "BOOTS", 0, false, Map.of("dyed_color", 0x00FF00)), "FARM_BOOTS");
        assertNotEquals(DONATE, judge(plain("FARM_HELMET", "HELMET"), rare).group(), "its boots have a color somebody collects");
    }

    @Test
    void anIronmanKeepsADropThatOthersPayFor() {
        prices.valuation(Valuation.NPC);
        salvageable.add("SHADOW_ASSASSIN_CHESTPLATE");
        var drop = gear(item("SHADOW_ASSASSIN_CHESTPLATE", "DUNGEON CHESTPLATE", 0, false, Map.of("baseStatBoostPercentage", 31)), "a");
        assertNotEquals(SALVAGE, judge(drop).group(), "nobody knows how rare it is");
        firm("SHADOW_ASSASSIN_CHESTPLATE", 9_000_000);
        assertNotEquals(SALVAGE, judge(drop).group(), "the Salvage menu does not call it safe either");
        firm("SHADOW_ASSASSIN_CHESTPLATE", 20_000);
        is(SALVAGE, "Not used in 20 days of playing", judge(drop));
        played = 1;
        is(CHECK, "A plain drop, no use seen yet", judge(drop));
    }

    @Test
    void whatIsUsedUpStaysAlsoWhereOnlyItsNameIsKnown() {
        for (String id : List.of("BOOSTER_COOKIE", "WHALE_BAIT", "TOXIC_ARROW_POISON", "ENDER_PEARL")) {
            prices.bazaar(id, 1_010_000, 1_000_000);
            var sack = new Held("all:" + id, id, id, Optional.empty(), ItemFacts.plain(id, id, List.of(id), 1), Optional.empty(), false,
                    List.of(in(Kind.CHESTS, "", 64)));
            is(KEEP, "You use it up", judge(sack));
        }
    }

    /** One seller's typing error is no reason to give an item away. */
    @Test
    void aLowestBinFarBelowTheUsualOneDecidesNothing() {
        prices.lowestBin("ASPECT_OF_THE_END", 50_000).averageBin("ASPECT_OF_THE_END", 40e6, 40e6).cleanBin("ASPECT_OF_THE_END", 50_000, 12);
        is(CHECK, "Price far below usual", judge(plain("ASPECT_OF_THE_END", "SWORD")));
        var entry = new MuseumEntry("ASPECT_OF_THE_END", "WEAPONS", "NOVICE", 5, Optional.empty(), Optional.empty(), List.of(), false, false);
        needs = new MuseumNeeds(Set.of("ASPECT_OF_THE_END"), new MuseumChains(List.of(entry)));
        is(CHECK, "Price far below usual", judge(plain("ASPECT_OF_THE_END", "SWORD")));
        needs = null;
        salvageable.add("SKELETON_LORD_HELMET");
        prices.lowestBin("SKELETON_LORD_HELMET", 5_000).averageBin("SKELETON_LORD_HELMET", 3e6, 3e6).cleanBin("SKELETON_LORD_HELMET", 5_000, 12);
        var drop = gear(item("SKELETON_LORD_HELMET", "DUNGEON HELMET", 0, false, Map.of("baseStatBoostPercentage", 31)), "a");
        is(CHECK, "Price far below usual", judge(drop));
        prices.valuation(Valuation.NPC);
        assertNotEquals(SALVAGE, judge(drop).group());
    }

    @Test
    void dungeonDropsAreSalvagedUnlessSpecial() {
        salvageable.add("SKELETON_GRUNT_HELMET");
        firm("SKELETON_GRUNT_HELMET", 9_000);
        played = 1;
        is(SALVAGE, "A plain drop", judge(gear(item("SKELETON_GRUNT_HELMET", "DUNGEON HELMET", 0, false, Map.of("baseStatBoostPercentage", 31)), "a")));
        assertNotEquals(SALVAGE, judge(gear(item("SKELETON_GRUNT_HELMET", "DUNGEON HELMET", 0, false, Map.of("baseStatBoostPercentage", 50)), "a")).group());
        assertNotEquals(SALVAGE, judge(gear(item("SKELETON_GRUNT_HELMET", "DUNGEON HELMET", 2, false, Map.of("baseStatBoostPercentage", 31)), "a")).group());
        firm("SKELETON_GRUNT_HELMET", 9_000_000);
        assertNotEquals(SALVAGE, judge(gear(item("SKELETON_GRUNT_HELMET", "DUNGEON HELMET", 0, false, Map.of("baseStatBoostPercentage", 31)), "a")).group());
    }

    @Test
    void accessoriesOnlyWithTheBagKnown() {
        firm("SPEED_TALISMAN", 60_000);
        var talisman = plain("SPEED_TALISMAN", "ACCESSORY");
        is(CHECK, "Open your Accessory Bag first", judge(talisman));
        bag = Set.of();
        is(CHECK, "Not in your Accessory Bag", judge(talisman));
        bag = Set.of("SPEED_RING");
        assertEquals(LIST, judge(talisman).group(), "the bag holds a higher tier");
        is(KEEP, "In your Accessory Bag", judge(gear(talisman.words(), "b", in(Kind.ACCESSORIES, "", 1))));
    }

    @Test
    void petsAndSharedChestsAreThePlayersCall() {
        prices.lowestBin("BEE;4", 3_000_000).lowestBin("TERMINATOR", 4e8);
        var words = item("PET", "", 0, false, Map.of());
        var bee = new Held("own:p", "BEE;4", "PET:BEE", Optional.of("p"), words, Optional.of(words), false, List.of(in(null, "", 1)));
        is(CHECK, "A pet: price by its level", judge(bee));
        var chest = new Held("all:TERMINATOR|x", "TERMINATOR", "TERMINATOR", Optional.empty(), item("TERMINATOR", "BOW", 0, false, Map.of()),
                Optional.empty(), false, List.of(in(Kind.CHESTS, "", 1)));
        is(CHECK, "Reopen the chest to check upgrades", judge(chest));
        prices.bazaar("ENCHANTED_COAL", 1_000, 990);
        var coal = new Held("all:C", "ENCHANTED_COAL", "ENCHANTED_COAL", Optional.empty(), item("ENCHANTED_COAL", "", 0, false, Map.of()),
                Optional.empty(), false, List.of(in(Kind.CHESTS, "", 640)));
        assertEquals(BAZAAR, judge(coal).group());
        coop = true;
        is(CHECK, "May be a partner's", judge(coal));
        assertEquals(BAZAAR, judge(stack("ENCHANTED_COAL", 640)).group(), "the backpacks are the player's own");
    }

    @Test
    void stacksGoWhereTheyBringMost() {
        prices.bazaar("COMPACTOR_PART", 1_000, 990).npc("COMPACTOR_PART", 10);
        var verdict = judge(stack("COMPACTOR_PART", 100));
        assertEquals(BAZAAR, verdict.group());
        assertEquals(99_000 * 0.9875, verdict.coins(), 1_300);
        prices.bazaar("NPC_THING", 100, 90).npc("NPC_THING", 400);
        is(NPC, "An NPC pays more", judge(stack("NPC_THING", 64)));
        prices.bazaar("THIN_BOOK", 90_000_000, 3_000_000);
        var thin = judge(stack("THIN_BOOK", 1));
        assertTrue(thin.group() == CHECK || thin.reason().equals("As a sell offer"), thin.toString());
        prices.bazaar("GOOD_BOOK", 1_000_000, 990_000);
        assertEquals(BAZAAR, judge(plain("GOOD_BOOK", "")).group(), "also with an id of its own");
        prices.lowestBin("LONE_THING", 5_000_000);
        is(CHECK, "Only on the Auction House", judge(stack("LONE_THING", 1, "Words")));
        is(CHECK, "Open Backpack 3 once more", judge(stack("LONE_THING", 1)));
        is(KEEP, "No price known", judge(stack("NOBODY_KNOWS", 3)));
        is(KEEP, "You use it up", judge(stack("GOD_POTION_2", 1, "Consumable", "Right-click to consume!")));
        prices.bazaar("SHARD_X", 500_000, 490_000);
        is(CHECK, "For attributes and fusions", judge(stack("SHARD_X", 5)));
    }

    @Test
    void anIronmanCanNotBuyItBack() {
        prices.valuation(Valuation.NPC).npc("ENCHANTED_COAL", 1_280).bazaar("ENCHANTED_COAL", 2_000, 1_900).npc("SKELETON_THING", 500);
        firm("ASPECT_OF_THE_END", 2_000_000);
        is(KEEP, "Can't be bought back", judge(stack("ENCHANTED_COAL", 640)));
        is(KEEP, "Can't be bought back", judge(plain("ASPECT_OF_THE_END", "SWORD")));
        said.put("all:ENCHANTED_COAL", Said.SPARE);
        is(NPC, "You don't need it", judge(stack("ENCHANTED_COAL", 640)));
    }

    @Test
    void everyVerdictHasAShortReasonWithoutTheWord() {
        for (var group : Group.values()) assertFalse(group.label.toLowerCase().contains("useless"));
        var facts = new TreeMap<String, Object>(Map.of("baseStatBoostPercentage", 20));
        for (var held : List.of(plain("A_SWORD", "SWORD"), stack("B", 5), gear(item("C_HELMET", "DUNGEON HELMET", 0, false, facts), "c"))) {
            var reason = judge(held).reason();
            assertTrue(!reason.isEmpty() && reason.length() <= 45, reason);
        }
    }
}
