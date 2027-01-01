package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.GearFacts;
import io.github.maltenn.skyblockultimate.api.item.ItemNeed;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.Prestige;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.UpgradeCost;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.AttributeLevels;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.features.items.DamagePlan.Kind;
import io.github.maltenn.skyblockultimate.features.items.DamagePlan.Step;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DamagePlanTest {
    private static final SkyblockItem SWORD = item("TEST_SWORD", ",\"modifier\":\"fabled\",\"hot_potato_count\":10",
            "Damage: +150", "Strength: +100", "Crit Damage: +50%", "This item can be reforged!", "LEGENDARY SWORD");
    private static final SkyblockItem CHEST = item("TEST_CHESTPLATE", ",\"modifier\":\"fierce\",\"hot_potato_count\":10",
            "Strength: +60", "Crit Damage: +30%", "Health: +200", "This item can be reforged!", "LEGENDARY CHESTPLATE");
    private static final Map<String, Long> SKILLS = Map.of("combat", 30L, "foraging", 20L, "enchanting", 25L, "hunting", 16L);

    private final Map<String, GearFacts> list = new HashMap<>();
    private final ItemUpgrades upgrades = new ItemUpgrades() {
        @Override public List<List<UpgradeCost>> starCosts(String id) { return List.of(); }
        @Override public Optional<Prestige> prestige(String id) { return Optional.empty(); }
        @Override public Optional<String> previousTier(String id) { return Optional.empty(); }
        @Override public java.util.OptionalInt catacombsLevel(String id) { return catacombs == 0 ? java.util.OptionalInt.empty() : java.util.OptionalInt.of(catacombs); }
        @Override public Optional<GearFacts> gear(String id) { return Optional.ofNullable(list.get(id)); }
    };
    private int catacombs;
    private final FixedPrices prices = new FixedPrices();

    private static SkyblockItem item(String id, String fields, String... lore) {
        return ItemReader.read(ItemReader.parseJson("{\"id\":\"" + id + "\"" + fields + "}"), id, List.of(lore), 1).orElseThrow();
    }

    private void gear(String id, String category, Map<String, Double> stats, ItemNeed... needs) {
        list.put(id, new GearFacts(id, id, category, Optional.of(Rarity.LEGENDARY), stats, 0, List.of(needs)));
    }

    private static DamageInput player(SkyblockItem weapon, AttributeLevels attributes, DamageInput.Accessories bag,
                                      Map<String, Integer> tuning, long points, DamageTarget target) {
        return new DamageInput(weapon, List.of(CHEST), Optional.of(List.of()), Optional.empty(), Optional.ofNullable(attributes),
                SKILLS, Map.of(), bag, tuning, points, DamageInput.style(weapon), target, 0, DamageInput.Pets.UNKNOWN, Set.of());
    }

    private static DamageInput player() {
        return player(SWORD, null, DamageInput.Accessories.UNKNOWN, Map.of(), 0, DamageTarget.ANYTHING);
    }

    private DamagePlan plan(DamageInput player) {
        return DamagePlan.of(player, prices, upgrades, OptionalLong.empty(), slayer -> -1);
    }

    private static Optional<Step> find(DamagePlan plan, String id) {
        return plan.steps().stream().filter(step -> step.id().equals(id)).findFirst();
    }

    @Test
    void theMostDamageForTheCoinsStandsFirst() {
        prices.bazaar("RECOMBOBULATOR_3000", 9e6, 8e6).bazaar("FUMING_POTATO_BOOK", 1.3e6, 1.2e6);
        var bought = plan(player()).steps().stream().filter(step -> step.kind() == Kind.PRICED).toList();
        assertTrue(bought.size() >= 3, bought.toString());
        for (int i = 1; i < bought.size(); i++) assertTrue(bought.get(i - 1).value() >= bought.get(i).value(), bought.toString());
    }

    @Test
    void withoutAWeaponThereIsNothingToSay() {
        assertEquals(List.of(), plan(player(null, null, DamageInput.Accessories.UNKNOWN, Map.of(), 0, DamageTarget.ANYTHING)).steps());
    }

    @Test
    void severalStepsAddUpInsideOneFactorAndMultiplyOverTwo() {
        var model = player().model();
        double two = model.gain(Map.of("strength", 100.0, "crit_damage", 100.0));
        double apart = ((1 + model.gain(Map.of("strength", 100.0)) / 100) * (1 + model.gain(Map.of("crit_damage", 100.0)) / 100) - 1) * 100;
        assertEquals(apart, two, 1e-6);
        assertTrue(model.gain(Map.of("strength", 200.0)) < 2.0001 * model.gain(Map.of("strength", 100.0)));
    }

    @Test
    void anotherWeaponCountsWithoutTheUpgradesOfTheOldOne() {
        gear("TEST_SWORD", "SWORD", Map.of("damage", 100.0, "strength", 60.0, "crit_damage", 40.0));
        gear("LIVID_DAGGER", "SWORD", Map.of("damage", 210.0, "strength", 60.0, "crit_chance", 100.0, "crit_damage", 50.0, "attack_speed", 50.0));
        prices.lowestBin("LIVID_DAGGER", 5e6);
        var swap = find(plan(player()), "swap/LIVID_DAGGER").orElseThrow();
        assertEquals(Kind.PRICED, swap.kind());
        assertTrue(swap.weapon());
        assertTrue(swap.percent() > 20, swap.toString());
        // A purse is spent on the gear one keeps: another weapon would change all the rest.
        assertFalse(plan(player()).affordable(1e9).contains(swap));
    }

    private static DamageInput with(String out, double bank, String... owned) {
        var one = player();
        var pets = new DamageInput.Pets(DamagePets.Pet.decode(out),
                Optional.of(java.util.Arrays.stream(owned).map(pet -> DamagePets.Pet.decode(pet).orElseThrow()).toList()), bank);
        return new DamageInput(one.weapon(), one.armor(), one.equipment(), one.body(), one.attributes(), one.skills(), one.essence(),
                one.accessories(), one.tuning(), one.points(), one.style(), one.target(), one.catacombs(), pets, one.home());
    }

    @Test
    void anotherPetCountsWithoutTheOneThatIsOut() {
        prices.lowestBin("TIGER;4+100", 40e6).lowestBin("TIGER;4", 18e6);
        var none = find(plan(with(";COMMON;0", 0)), "swap/pet/TIGER;4").orElseThrow();
        var wolf = find(plan(with("LION;LEGENDARY;100", 0)), "swap/pet/TIGER;4").orElseThrow();
        assertTrue(none.percent() > wolf.percent() && wolf.percent() > 0, none + " " + wolf);
        assertTrue(none.swap() && !none.weapon());
        assertEquals(Kind.LATER, find(plan(with(";COMMON;0", 0)), "swap/pet/TIGER;4/young").orElseThrow().kind());
        // Without knowing what is out nothing is said about pets.
        assertTrue(plan(player()).steps().stream().noneMatch(step -> step.source() == DamagePlan.Source.PETS));
    }

    @Test
    void perksTellRaritiesOfOnePetApart() {
        prices.lowestBin("GRIFFIN;0+100", 1e6).lowestBin("GRIFFIN;5+100", 60e6);
        var plan = plan(with(";COMMON;0", 0));
        var common = find(plan, "swap/pet/GRIFFIN;0").orElseThrow();
        var mythic = find(plan, "swap/pet/GRIFFIN;5").orElseThrow();
        // Sacred Strength, although the numbers on top of both pets are the same.
        assertTrue(mythic.percent() > common.percent() + 1, common + " " + mythic);
        assertTrue(mythic.more().stream().anyMatch(line -> line.startsWith("Not counted: better Diana mobs")), mythic.toString());
    }

    @Test
    void aPerkForOneWeaponCountsWithThatWeaponOnly() {
        var dragon = DamagePets.Pet.decode("ENDER_DRAGON;LEGENDARY;100").orElseThrow();
        var player = with(";COMMON;0", 0);
        var aspect = player(item("ASPECT_OF_THE_DRAGON", "", "LEGENDARY SWORD"), null, DamageInput.Accessories.UNKNOWN, Map.of(), 0, DamageTarget.ANYTHING);
        assertEquals(50, DamagePets.perks(dragon, aspect).get("damage"), 1e-9);
        assertEquals(30, DamagePets.perks(dragon, aspect).get("strength"), 1e-9);
        assertEquals(0, DamagePets.perks(dragon, player).getOrDefault("damage", 0.0), 1e-9);
        var pigman = DamagePets.Pet.decode("PIGMAN;LEGENDARY;100").orElseThrow();
        assertEquals(0, DamagePets.perks(pigman, player).getOrDefault("damage", 0.0), 1e-9);
    }

    @Test
    void thePetThatIsOutIsNeverTakenForNothing() {
        prices.lowestBin("TIGER;4+100", 40e6);
        double alone = find(plan(with(";COMMON;0", 0)), "swap/pet/TIGER;4").orElseThrow().percent();
        for (String out : List.of("TYRANNOSAURUS;LEGENDARY;100", "RAT;MYTHIC;100", "PHOENIX;VERY_SPECIAL;100", "MEGALODON;LEGENDARY;100")) {
            assertTrue(find(plan(with(out, 0)), "swap/pet/TIGER;4").map(DamagePlan.Step::percent).orElse(0.0) < alone - 5, out);
        }
        // What nobody can count is said beside the advice.
        var tank = find(plan(with("ANKYLOSAURUS;LEGENDARY;100", 0)), "swap/pet/TIGER;4").orElseThrow();
        assertTrue(tank.more().stream().anyMatch(line -> line.startsWith("Your Ankylosaurus also has half your Defense as Strength")), tank.toString());
    }

    @Test
    void petsBoundToTheirOwnerAreNotOffered() {
        assertTrue(DamagePets.all().stream().noneMatch(pet -> pet.type().equals("KUUDRA") || pet.type().equals("GRANDMA_WOLF")));
        assertTrue(DamagePets.known(DamagePets.Pet.decode("KUUDRA;LEGENDARY;100").orElseThrow()));
    }

    @Test
    void whatThePlayerOwnsIsNotSoldToThem() {
        prices.lowestBin("TIGER;3+100", 18e6).lowestBin("LION;2+100", 9e6);
        var plan = plan(with("WOLF;EPIC;40", 0, "TIGER;LEGENDARY;90", "WOLF;EPIC;40"));
        var mine = find(plan, "swap/pet/TIGER;4").orElseThrow();
        assertEquals(Kind.FREE, mine.kind());
        assertEquals("Take out your Tiger", mine.name());
        assertTrue(find(plan, "swap/pet/TIGER;3").isEmpty());
        assertTrue(find(plan, "swap/pet/LION;2").isEmpty(), "Worse than the pet they have");
        assertEquals("Tiger to level 100", find(plan, "pet/TIGER;4").orElseThrow().name());
    }

    @Test
    void theGoldenDragonCountsTheCoinsInTheBank() {
        prices.lowestBin("GOLDEN_DRAGON;4+200", 855e6);
        double poor = DamagePets.perks(DamagePets.Pet.decode("GOLDEN_DRAGON;LEGENDARY;200").orElseThrow(), with(";COMMON;0", 1e7)).get("any");
        double rich = DamagePets.perks(DamagePets.Pet.decode("GOLDEN_DRAGON;LEGENDARY;200").orElseThrow(), with(";COMMON;0", 5e9)).get("any");
        assertEquals(2.5, poor, 1e-9);
        assertEquals(250, rich, 1e-9);
        assertTrue(DamagePets.stats(DamagePets.Pet.decode("GOLDEN_DRAGON;LEGENDARY;100").orElseThrow()).values().stream().allMatch(v -> v == 0));
    }

    @Test
    void theStatsMenuCountedThePetOfThatDay() {
        var body = Optional.of(new DamageStats.Body(Map.of("strength", 300.0, "crit_damage", 200.0, "crit_chance", 50.0), 1, "LION;LEGENDARY;100"));
        var one = with("LION;LEGENDARY;100", 0);
        var same = new DamageInput(one.weapon(), one.armor(), one.equipment(), body, one.attributes(), one.skills(), one.essence(),
                one.accessories(), one.tuning(), one.points(), one.style(), one.target(), one.catacombs(), one.pets(), one.home());
        var other = new DamageInput(one.weapon(), one.armor(), one.equipment(), body, one.attributes(), one.skills(), one.essence(),
                one.accessories(), one.tuning(), one.points(), one.style(), one.target(), one.catacombs(), with("TIGER;LEGENDARY;100", 0).pets(), one.home());
        assertEquals(35, same.model().stat("strength") - other.model().stat("strength"), 1e-9);
        assertEquals(50, other.model().stat("crit_damage") - same.model().stat("crit_damage"), 1e-9);
    }

    @Test
    void whatThePlayerCannotUseYetComesLast() {
        gear("LIVID_DAGGER", "SWORD", Map.of("damage", 210.0, "crit_chance", 100.0, "crit_damage", 50.0, "attack_speed", 50.0),
                new ItemNeed("DUNGEON_TIER", "catacombs", 5));
        prices.lowestBin("LIVID_DAGGER", 5e6);
        var plan = plan(player());
        var dagger = find(plan, "swap/LIVID_DAGGER").orElseThrow();
        // Nobody has seen which floors are done: that is no reason to call it locked.
        assertEquals("Check that F5 is done", dagger.place());
        assertTrue(dagger.unsure() && dagger.kind() == Kind.PRICED, dagger.toString());
        // Gear that needs the same floor proves it.
        gear("TEST_CHESTPLATE", "CHESTPLATE", Map.of("strength", 40.0), new ItemNeed("DUNGEON_TIER", "catacombs", 6));
        assertFalse(find(plan(player()), "swap/LIVID_DAGGER").orElseThrow().unsure());
        // A level that is known and too low is.
        gear("LIVID_DAGGER", "SWORD", Map.of("damage", 210.0, "crit_chance", 100.0, "crit_damage", 50.0), new ItemNeed("SKILL", "COMBAT", 45));
        plan = plan(player());
        assertEquals("Needs Combat 45", plan.steps().getLast().place());
        assertEquals(Kind.LATER, plan.steps().getLast().kind());
        gear("LIVID_DAGGER", "SWORD", Map.of("damage", 210.0, "crit_chance", 100.0, "crit_damage", 50.0), new ItemNeed("SKILL", "FISHING", 45));
        assertEquals("Check Fishing 45", find(plan(player()), "swap/LIVID_DAGGER").orElseThrow().place());
    }

    @Test
    void theCatacombsAskForALevelOfTheirOwn() {
        gear("LIVID_DAGGER", "SWORD", Map.of("damage", 210.0, "crit_chance", 100.0, "crit_damage", 50.0));
        catacombs = 25;
        prices.lowestBin("LIVID_DAGGER", 5e6);
        assertFalse(find(plan(player()), "swap/LIVID_DAGGER").orElseThrow().unsure());
        var there = player(SWORD, null, DamageInput.Accessories.UNKNOWN, Map.of(), 0, DamageTarget.CATACOMBS);
        assertEquals("Check Catacombs 25", find(plan(there), "swap/LIVID_DAGGER").orElseThrow().place());
        var low = new DamageInput(there.weapon(), there.armor(), there.equipment(), there.body(), there.attributes(), there.skills(), there.essence(),
                there.accessories(), there.tuning(), there.points(), there.style(), there.target(), 20, there.pets(), there.home());
        assertEquals("Needs Catacombs 25", find(plan(low), "swap/LIVID_DAGGER").orElseThrow().place());
    }

    @Test
    void anotherWeaponFromTheChestCostsNothing() {
        gear("LIVID_DAGGER", "SWORD", Map.of("damage", 210.0, "crit_chance", 100.0, "crit_damage", 50.0));
        gear("ASPECT_OF_THE_DRAGON", "SWORD", Map.of("damage", 200.0, "crit_chance", 100.0, "crit_damage", 45.0));
        prices.lowestBin("LIVID_DAGGER", 5e6).lowestBin("ASPECT_OF_THE_DRAGON", 1e6);
        var one = player();
        var plan = plan(new DamageInput(one.weapon(), one.armor(), one.equipment(), one.body(), one.attributes(), one.skills(), one.essence(),
                one.accessories(), one.tuning(), one.points(), one.style(), one.target(), one.catacombs(), one.pets(), Set.of("LIVID_DAGGER")));
        var mine = find(plan, "swap/LIVID_DAGGER").orElseThrow();
        assertEquals(Kind.FREE, mine.kind());
        assertTrue(mine.coins().isEmpty() && mine.parts().isEmpty(), mine.toString());
        assertTrue(find(plan, "swap/ASPECT_OF_THE_DRAGON").isEmpty(), "Worse than what they have");
    }

    @Test
    void onePieceTakesOneUltimateEnchantment() {
        // The cheap one first, the strong one for more: both are shown, one is counted.
        prices.bazaar("ENCHANTMENT_ULTIMATE_INFERNO_1", 200_000, 100_000).bazaar("ENCHANTMENT_ULTIMATE_FATAL_TEMPO_1", 90e6, 80e6);
        var plan = plan(player());
        var both = plan.steps().stream().filter(step -> !step.once().isEmpty()).toList();
        assertEquals(2, both.size(), plan.steps().toString());
        assertEquals(1, plan.affordable(1e12).stream().filter(step -> !step.once().isEmpty()).count());
    }

    @Test
    void aPetWithAWeaponPerkNeedsNoWeapon() {
        var none = with("ENDER_DRAGON;LEGENDARY;100", 0);
        var player = new DamageInput(null, none.armor(), none.equipment(), none.body(), none.attributes(), none.skills(), none.essence(),
                none.accessories(), none.tuning(), none.points(), none.style(), none.target(), none.catacombs(), none.pets(), none.home());
        assertEquals(List.of(), plan(player).steps());
    }

    @Test
    void nobodyCanBuyWhatHasNoPriceOnTheMarket() {
        gear("TEST_SWORD", "SWORD", Map.of("damage", 100.0, "crit_damage", 40.0));
        gear("LIVID_DAGGER", "SWORD", Map.of("damage", 210.0, "crit_damage", 50.0));
        assertTrue(find(plan(player()), "swap/LIVID_DAGGER").isEmpty());
        prices.valuation(Valuation.NPC);
        assertEquals(Kind.UNPRICED, find(plan(player()), "swap/LIVID_DAGGER").orElseThrow().kind());
    }

    @Test
    void attributesTakeAsManyLevelsAsAnybodyNotices() {
        var known = Map.of("SHARD_WARRIOR", new AttributeLevels.Level("Warrior", 1, 1, 30, true));
        prices.bazaar("SHARD_FLASH", 10_000, 9_000).bazaar("SHARD_ENDER", 5_000, 4_000);
        var plan = plan(player(SWORD, new AttributeLevels(known, true, 1), DamageInput.Accessories.UNKNOWN, Map.of(), 0, DamageTarget.ANYTHING));
        var light = find(plan, "attribute/SHARD_FLASH").orElseThrow();
        assertTrue(light.percent() >= .5 || light.name().endsWith(" X"), light.toString());
        assertEquals(light.parts().get("SHARD_FLASH") * 10_000.0, light.coins().orElseThrow(), 1);
        // Not on every page read yet: nobody knows whether they have it.
        plan = plan(player(SWORD, new AttributeLevels(known, false, 1), DamageInput.Accessories.UNKNOWN, Map.of(), 0, DamageTarget.ANYTHING));
        assertTrue(find(plan, "attribute/SHARD_FLASH").isEmpty());
    }

    @Test
    void tuningNamesOnlyAMoveThatIsWorthTheVisit() {
        var wrong = player(SWORD, null, DamageInput.Accessories.UNKNOWN, Map.of("intelligence", 60), 60, DamageTarget.ANYTHING);
        var move = find(plan(wrong), "power/tuning").orElseThrow();
        assertEquals(Kind.FREE, move.kind());
        assertEquals(60, move.more().stream().mapToInt(line -> Integer.parseInt(line.split(" ")[0])).sum());
        assertTrue(move.more().stream().noneMatch(line -> line.contains("Attack Speed")), move.toString());
        var best = new HashMap<String, Integer>();
        for (String line : move.more()) best.put(DamageStats.key(line.split(" into ")[1]), Integer.parseInt(line.split(" ")[0]));
        assertTrue(find(plan(player(SWORD, null, DamageInput.Accessories.UNKNOWN, best, 60, DamageTarget.ANYTHING)), "power/tuning").isEmpty());
    }

    @Test
    void aBookAgainstOneKindOfMobCountsInFullOnlyInThatFight() {
        prices.bazaar("ENCHANTMENT_ENDER_SLAYER_6", 300_000, 200_000).bazaar("ENCHANTMENT_SMITE_6", 300_000, 200_000);
        var sword = item("TEST_SWORD", ",\"modifier\":\"fabled\",\"enchantments\":{\"ender_slayer\":5}", "Damage: +150", "Strength: +100",
                "This item can be reforged!", "LEGENDARY SWORD");
        String id = "gear/TEST_SWORD/Ender Slayer VI";
        var any = find(plan(player(sword, null, DamageInput.Accessories.UNKNOWN, Map.of(), 0, DamageTarget.ANYTHING)), id);
        var ender = find(plan(player(sword, null, DamageInput.Accessories.UNKNOWN, Map.of(), 0, DamageTarget.ENDER)), id).orElseThrow();
        assertTrue(ender.percent() > 3 * any.map(Step::percent).orElse(0.0), any + " " + ender);
        assertTrue(find(plan(player(sword, null, DamageInput.Accessories.UNKNOWN, Map.of(), 0, DamageTarget.WOLVES)), id).isEmpty());
    }

    @Test
    void accessoriesComeInBundlesThatDoNotCountTwice() {
        var book = new PowerStoneBook();
        book.powers.put("strong", new PowerStoneBook.Sample(new PowerStoneReading.Power("Strong", Optional.empty(),
                Map.of("strength", new PowerStoneReading.Stat("strength", "Strength", "", 40)), Map.of(), true, false, 0), 500));
        var climbs = java.util.stream.IntStream.range(0, 60).mapToObj(i -> new DamageInput.Accessories.Climb("TEST_" + i, "Ring " + i, 8,
                java.util.OptionalDouble.of(50_000 + 10_000 * i), true)).toList();
        var bag = new DamageInput.Accessories(500, "Strong", book, climbs);
        var plan = plan(player(SWORD, null, bag, Map.of(), 0, DamageTarget.ANYTHING));
        var bundles = plan.steps().stream().filter(step -> step.id().startsWith("power/climb")).toList();
        assertEquals(3, bundles.size(), plan.steps().toString());
        double sum = bundles.stream().mapToDouble(step -> step.coins().orElseThrow()).sum();
        int taken = bundles.stream().mapToInt(step -> Integer.parseInt(step.place().split(" ")[0])).sum();
        assertEquals(climbs.subList(0, taken).stream().mapToDouble(climb -> climb.coins().orElseThrow()).sum(), sum, 1);
    }

    @Test
    void aPowerThatNeedsMoreCombatComesLast() {
        var book = new PowerStoneBook();
        for (String name : List.of("Strong", "Bloody")) {
            book.powers.put(name.toLowerCase(java.util.Locale.ROOT), new PowerStoneBook.Sample(new PowerStoneReading.Power(name, Optional.empty(),
                    Map.of("strength", new PowerStoneReading.Stat("strength", "Strength", "", name.equals("Strong") ? 20 : 90)), Map.of(),
                    name.equals("Strong"), name.equals("Bloody"), 0), 500));
        }
        prices.valuation(Valuation.NPC);
        for (String level : List.of("XXV", "XXXV")) {
            book.guide.put("bloody", new PowerStoneReading.GuideEntry("Bloody", Optional.of("Beating Heart"), false, Optional.of(level), 0));
            var step = find(plan(player(SWORD, null, new DamageInput.Accessories(500, "Strong", book, List.of()), Map.of(), 0, DamageTarget.ANYTHING)),
                    "power/Bloody").orElseThrow();
            assertEquals(level.equals("XXV") ? Kind.UNPRICED : Kind.LATER, step.kind());
            assertEquals(level.equals("XXXV"), step.more().contains("Needs Combat 35"), step.toString());
        }
    }

    @Test
    void skillsComeAfterEverythingForCoins() {
        var plan = plan(player());
        var combat = find(plan, "skill/combat").orElseThrow();
        assertEquals("Combat 31", combat.name());
        assertEquals(Kind.PLAY, combat.kind());
        assertTrue(plan.steps().indexOf(combat) > plan.steps().stream().filter(step -> step.kind() == Kind.PRICED).count() - 1);
    }

    @Test
    void theNeedsOfEveryCandidateCanBeSaid() {
        assertTrue(DamageAttributes.all().size() >= 40);
        for (var one : DamageAttributes.all()) assertTrue(one.shards(0, DamageAttributes.MOST) > one.shards(0, 1), one.shard());
    }

    // Staying alive

    private static DamageInput reading(String now, String then, double chance, double speed, DamageModel.Style style,
                                       DamageTarget target, Set<String> home) {
        var one = with(now, 0);
        var body = new DamageStats.Body(Map.of("strength", 300.0, "crit_damage", 200.0, "crit_chance", chance,
                "attack_speed", speed, "health", 1000.0, "defense", 400.0, "intelligence", 500.0), 1, then);
        return new DamageInput(one.weapon(), List.of(), one.equipment(), Optional.of(body), one.attributes(), one.skills(),
                one.essence(), one.accessories(), one.tuning(), one.points(), style, target, 0, one.pets(), home);
    }

    @Test
    void savedStatsLoseOnlyTheOldItemAndPet() {
        String then = "LION;EPIC;100;ANTIQUE_REMEDIES";
        for (String now : List.of("LION;EPIC;100;PET_ITEM_SPOOKY_CUPCAKE", "TIGER;EPIC;100;GOLD_CLAWS", then)) {
            var model = reading(now, then, 60, 0, DamageModel.Style.MELEE, DamageTarget.ENDER, Set.of()).model();
            assertEquals(now.equals(then) ? 400 : now.startsWith("TIGER") ? 325 : 390, model.stat("strength"), 1e-8);
            assertEquals(now.startsWith("TIGER") ? 325 : 250, model.stat("crit_damage"), 1e-8);
        }
        assertEquals(400, reading(then, "LION;EPIC;100", 60, 0, DamageModel.Style.MELEE, DamageTarget.ENDER, Set.of())
                .model().stat("strength"), 1e-8);
        assertEquals(40, with(then, 0).model().stat("strength") - with("LION;EPIC;100;-", 0).model().stat("strength"), 1e-8);
    }

    @Test
    void tierBoostAddsAndRemovesOneTierOfPerks() {
        String base = "SKELETON;EPIC;100;";
        String boosted = base + "PET_ITEM_TIER_BOOST";
        prices.lowestBin("PET_ITEM_TIER_BOOST", 100).lowestBin("CROCHET_TIGER_PLUSHIE", 2000);
        var before = reading(base + "-", base + "-", 100, 0, DamageModel.Style.ARROWS, DamageTarget.CATACOMBS, Set.of());
        var gain = find(plan(before), "item/PET_ITEM_TIER_BOOST").orElseThrow();
        assertEquals(50, gain.stats().get("hit"));
        assertEquals(30, gain.stats().get("strength"));
        var after = reading(boosted, boosted, 100, 0, DamageModel.Style.ARROWS, DamageTarget.CATACOMBS, Set.of());
        var loss = find(plan(after), "item/CROCHET_TIGER_PLUSHIE").orElseThrow();
        assertEquals(-50, loss.stats().get("hit"));
        assertEquals(-30, loss.stats().get("strength"));
        assertTrue(loss.more().contains("Replaces Tier Boost"));
        assertTrue(loss.more().contains("New rarity: Epic"));
        assertTrue(loss.percent() < 35);
    }

    @Test
    void oneItemInThePurseAndTheOtherPetsActualItemInTheSwap() {
        prices.bazaar("PET_ITEM_BIG_TEETH_COMMON", 100, 90).lowestBin("HEPHAESTUS_PLUSHIE", 500_000);
        var plan = plan(with("WOLF;RARE;10;PET_ITEM_EXP_SHARE", 0, "TIGER;EPIC;100;-", "TIGER;EPIC;100;GOLD_CLAWS"));
        var swap = find(plan, "swap/pet/TIGER;3").orElseThrow();
        assertEquals(74, swap.stats().get("crit_damage"), 1e-8);
        assertTrue(swap.more().toString().contains("Then "));
        assertTrue(swap.more().toString().contains("Gold Claws"));
        var cheap = find(plan, "item/PET_ITEM_BIG_TEETH_COMMON").orElseThrow();
        assertTrue(cheap.more().contains("Replaces Exp Share"), cheap.toString());
        assertEquals(100, cheap.coins().orElseThrow());
        assertTrue(find(plan, "item/HEPHAESTUS_PLUSHIE").isPresent());
        var purse = plan.affordable(1e9);
        assertFalse(purse.contains(swap));
        assertEquals(List.of(cheap), purse.stream().filter(step -> step.source() == DamagePlan.Source.PETS).toList());
        var unknown = plan(with("WOLF;RARE;10", 0));
        assertTrue(find(unknown, cheap.id()).orElseThrow().unsure());
        assertTrue(unknown.affordable(1e9).stream().noneMatch(step -> step.source() == DamagePlan.Source.PETS));
    }

    @Test
    void capsOwnedItemsAndNoMarket() {
        String wolf = "WOLF;EPIC;100;PET_ITEM_LUCKY_CLOVER";
        String plushie = "CROCHET_TIGER_PLUSHIE";
        prices.lowestBin(plushie, 1000).lowestBin("PET_ITEM_BIG_TEETH_COMMON", 1);
        var capped = plan(reading(wolf, wolf, 100, 100, DamageModel.Style.ARROWS, DamageTarget.CATACOMBS, Set.of()));
        assertTrue(find(capped, "item/" + plushie).isEmpty());
        assertTrue(find(capped, "item/PET_ITEM_BIG_TEETH_COMMON").isEmpty());
        var near = reading(wolf, wolf, 100, 85, DamageModel.Style.ARROWS, DamageTarget.CATACOMBS, Set.of(plushie));
        var free = find(plan(near), "item/" + plushie).orElseThrow();
        assertEquals(Kind.FREE, free.kind());
        assertTrue(free.parts().isEmpty());
        assertTrue(free.more().contains("Replaces Lucky Clover"));
        assertEquals(100 * (2 / 1.85 - 1), free.percent(), 1e-8);
        prices.valuation(Valuation.NPC);
        assertEquals(Kind.FREE, find(plan(near), free.id()).orElseThrow().kind());
        var restricted = find(plan(with(wolf, 0)), "item/HEPHAESTUS_PLUSHIE").orElseThrow();
        assertEquals(Kind.UNPRICED, restricted.kind());
        assertTrue(restricted.coins().isEmpty());
    }

    @Test
    void abilityAndDefenseAndThePriceOfGivingUpDamage() {
        String sheep = "SHEEP;LEGENDARY;100;-";
        var mage = reading(sheep, sheep, 100, 0, DamageModel.Style.ABILITY, DamageTarget.ENDER, Set.of());
        prices.lowestBin("PET_ITEM_TEXTBOOK", 2000);
        assertEquals(100, find(plan(mage), "item/PET_ITEM_TEXTBOOK").orElseThrow().stats().get("intelligence"));
        assertTrue(find(plan(mage), "item/HEPHAESTUS_PLUSHIE").isEmpty());
        String tiger = "TIGER;EPIC;100;GOLD_CLAWS";
        var defense = alive(seen(with(tiger, 0), 1000, 400)).orElseThrow();
        var scales = find(defense, "item/REINFORCED_SCALES").orElseThrow();
        assertTrue(scales.coins().isEmpty());
        assertEquals(Kind.TRADE, scales.kind());
        assertTrue(scales.damage() < -.5);
        assertEquals(8, scales.percent(), 1e-8);
        var whale = alive(seen(with("BLUE_WHALE;LEGENDARY;100;-", 0), 1000, 1000)).orElseThrow();
        assertTrue(find(whale, "item/HEPHAESTUS_RELIC").isPresent());
    }

    @Test
    void paperPlayers() {
        prices.lowestBin("CROCHET_TIGER_PLUSHIE", 250_000).lowestBin("PET_ITEM_BIG_TEETH_COMMON", 12_000)
                .lowestBin("PET_ITEM_SPOOKY_CUPCAKE", 60_000).lowestBin("MINOS_RELIC", 20e6)
                .lowestBin("HEPHAESTUS_RELIC", 70e6).lowestBin("HEPHAESTUS_PLUSHIE", 30e6)
                .bazaar("FUMING_POTATO_BOOK", 1.3e6, 1.2e6).bazaar("RECOMBOBULATOR_3000", 9e6, 8e6);
        var early = new DamageInput(item("ASPECT_OF_THE_END", "", "Damage: +100", "Strength: +100", "RARE SWORD"),
                List.of(), Optional.empty(), Optional.empty(), Optional.empty(), Map.of("combat", 8L, "foraging", 5L), Map.of(),
                DamageInput.Accessories.UNKNOWN, Map.of(), 0, DamageModel.Style.MELEE, DamageTarget.ANYTHING, 0,
                with("LION;COMMON;12;-", 0).pets(), Set.of());
        var late = new DamageInput(item("JUJU_SHORTBOW", ",\"modifier\":\"spiritual\",\"hot_potato_count\":10",
                "Damage: +310", "Strength: +40", "Crit Damage: +110%", "EPIC BOW"), List.of(CHEST), Optional.empty(),
                Optional.of(new DamageStats.Body(Map.of("strength", 780.0, "crit_damage", 690.0, "crit_chance", 100.0,
                        "attack_speed", 80.0), 1, "GOLDEN_DRAGON;LEGENDARY;200;-")), Optional.empty(),
                Map.of("combat", 60L, "foraging", 45L), Map.of(), DamageInput.Accessories.UNKNOWN, Map.of(), 0, DamageModel.Style.ARROWS,
                DamageTarget.CATACOMBS, 35, with("GOLDEN_DRAGON;LEGENDARY;200;-", 1e9).pets(), Set.of());
        assertEquals(List.of("Spooky Cupcake", "Hephaestus Plushie", "Lion to level 100", "Combat 9", "Foraging 6"), firstFive(early));
        assertEquals(List.of("Enchantment Table", "Big Teeth", "Hephaestus Plushie", "5 Fuming Potato Books", "Recombobulator"),
                firstFive(with("TIGER;EPIC;85;PET_ITEM_EXP_SHARE", 0)));
        assertEquals(List.of("Enchantment Table", "Spooky Cupcake", "5 Fuming Potato Books", "Recombobulator", "Hephaestus Relic"),
                firstFive(late));
    }

    private List<String> firstFive(DamageInput one) {
        return plan(one).steps().stream().limit(5).map(Step::name).toList();
    }

    private static DamageInput seen(DamageInput one, double health, double defense) {
        var body = Optional.of(new DamageStats.Body(Map.of("strength", 300.0, "crit_damage", 200.0, "crit_chance", 50.0,
                "health", health, "defense", defense), 1, one.pets().out().map(DamagePets.Pet::encode).orElse("")));
        return new DamageInput(one.weapon(), one.armor(), one.equipment(), body, one.attributes(), one.skills(), one.essence(),
                one.accessories(), one.tuning(), one.points(), one.style(), one.target(), one.catacombs(), one.pets(), one.home());
    }

    private Optional<DamagePlan> alive(DamageInput player) {
        return DamagePlan.alive(player, prices, upgrades, OptionalLong.empty(), slayer -> -1);
    }

    @Test
    void nothingIsSaidAboutHealthNobodyHasSeen() {
        assertTrue(alive(player()).isEmpty());
        var body = new DamageStats.Body(Map.of("strength", 300.0), 1, "");
        var one = player();
        assertTrue(alive(new DamageInput(one.weapon(), one.armor(), one.equipment(), Optional.of(body), one.attributes(), one.skills(),
                one.essence(), one.accessories(), one.tuning(), one.points(), one.style(), one.target(), one.catacombs(), one.pets(), one.home())).isEmpty());
        // What the armor has comes on top.
        assertEquals(1200, seen(player(), 1000, 400).life().orElseThrow().health(), 1e-9);
    }

    @Test
    void whatKeepsAlivePerCoinStandsFirst() {
        prices.bazaar("FUMING_POTATO_BOOK", 1.3e6, 1.2e6).bazaar("ENCHANTMENT_GROWTH_6", 2e6, 1e6).bazaar("ENCHANTMENT_PROTECTION_6", 2e6, 1e6);
        var plan = alive(seen(player(), 1000, 400)).orElseThrow();
        assertTrue(plan.alive());
        var bought = plan.steps().stream().filter(step -> step.kind() == Kind.PRICED).toList();
        assertTrue(!bought.isEmpty(), plan.steps().toString());
        for (int i = 1; i < bought.size(); i++) assertTrue(bought.get(i - 1).value() >= bought.get(i).value(), bought.toString());
        assertTrue(bought.stream().allMatch(step -> step.damage() > -.5), bought.toString());
        var books = find(plan, "gear/TEST_CHESTPLATE/5 Fuming Potato Books").orElseThrow();
        assertEquals(new LifeModel(1200, 400, 0, 0).gain(Map.of("health", 20.0, "defense", 10.0)), books.percent(), 1e-9);
        assertEquals(0, books.damage(), 1e-9);
        // Nothing of it is on the sword.
        assertTrue(plan.steps().stream().noneMatch(step -> step.place().equals("TEST_SWORD")), plan.steps().toString());
        assertTrue(plan.steps().stream().noneMatch(DamagePlan.Step::weapon));
    }

    @Test
    void everyStepCanBeToldApart() {
        prices.bazaar("FUMING_POTATO_BOOK", 1.3e6, 1.2e6).bazaar("RECOMBOBULATOR_3000", 9e6, 8e6);
        var armor = new java.util.ArrayList<SkyblockItem>();
        // Two that gain much by a reforge, and two that already have some of it.
        for (String kind : List.of("HELMET", "CHESTPLATE", "LEGGINGS", "BOOTS")) {
            boolean plain = kind.equals("HELMET") || kind.equals("BOOTS");
            armor.add(item("TEST_" + kind, plain ? "" : ",\"modifier\":\"wise\"", "Health: +200", "Defense: +100",
                    "This item can be reforged!", "LEGENDARY " + kind));
        }
        var one = seen(player(), 1000, 400);
        var player = new DamageInput(one.weapon(), armor, one.equipment(), one.body(), one.attributes(), one.skills(), one.essence(),
                one.accessories(), one.tuning(), one.points(), one.style(), one.target(), one.catacombs(), one.pets(), one.home());
        for (var plan : List.of(plan(player), alive(player).orElseThrow())) {
            var ids = plan.steps().stream().map(Step::id).toList();
            assertEquals(ids.stream().distinct().toList(), ids);
        }
    }

    @Test
    void aReforgeThatCostsDamageStandsApartAndSaysSo() {
        var plan = alive(seen(player(), 1000, 400)).orElseThrow();
        var heavy = find(plan, "gear/TEST_CHESTPLATE/Heavy reforge").orElseThrow();
        assertEquals(Kind.TRADE, heavy.kind());
        assertTrue(heavy.percent() > 1 && heavy.damage() < -.5, heavy.toString());
        assertTrue(heavy.more().contains("Replaces Fierce"), heavy.toString());
        assertTrue(plan.affordable(1e12).stream().noneMatch(step -> step.kind() == Kind.TRADE));
    }

    @Test
    void defenseAgainstOneKindOfMobCountsInThatFight() {
        prices.bazaar("SHARD_ZEALOT", 20_000, 10_000).bazaar("SHARD_BEZAL", 20_000, 10_000).bazaar("SHARD_GROVE", 20_000, 10_000);
        var known = new AttributeLevels(Map.of("SHARD_WARRIOR", new AttributeLevels.Level("Warrior", 1, 1, 30, true)), true, 1);
        var voidgloom = alive(seen(player(SWORD, known, DamageInput.Accessories.UNKNOWN, Map.of(), 0, DamageTarget.ENDER), 1000, 400)).orElseThrow();
        assertTrue(find(voidgloom, "attribute/SHARD_ZEALOT").isPresent(), voidgloom.steps().toString());
        assertTrue(find(voidgloom, "attribute/SHARD_BEZAL").isEmpty());
        assertTrue(find(voidgloom, "attribute/SHARD_GROVE").isPresent());
        // It never comes into the list for damage.
        assertTrue(plan(player(SWORD, known, DamageInput.Accessories.UNKNOWN, Map.of(), 0, DamageTarget.ENDER)).steps().stream()
                .noneMatch(step -> step.id().equals("attribute/SHARD_ZEALOT") || step.id().equals("attribute/SHARD_GROVE")));
    }

    @Test
    void aPetForHealthSaysWhatTheOldOneDidForTheDamage() {
        prices.lowestBin("BLUE_WHALE;4+100", 20e6).lowestBin("BLUE_WHALE;4", 9e6);
        var plan = alive(seen(with("TIGER;LEGENDARY;100", 0), 1000, 400)).orElseThrow();
        var whale = find(plan, "swap/pet/BLUE_WHALE;4").orElseThrow();
        assertEquals(Kind.TRADE, whale.kind());
        assertTrue(whale.percent() > 30 && whale.damage() < -10, whale.toString());
        // The whale's own part in the menu goes when it goes.
        var out = seen(with("BLUE_WHALE;LEGENDARY;100", 0), 1000, 400);
        var other = new DamageInput(out.weapon(), out.armor(), out.equipment(), out.body(), out.attributes(), out.skills(), out.essence(),
                out.accessories(), out.tuning(), out.points(), out.style(), out.target(), out.catacombs(), with("TIGER;LEGENDARY;100", 0).pets(), out.home());
        var left = other.life().orElseThrow();
        assertTrue(left.health() < 1000 && left.defense() < 400, left.toString());
    }

    @Test
    void moreHealthIsNoDamage() {
        var one = seen(player(), 1000, 400);
        var two = seen(player(), 9000, 2000);
        assertEquals(one.model().outcome(Map.of()), two.model().outcome(Map.of()), 1e-9);
    }
}
