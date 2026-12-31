package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.DianaLoot.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventoryShifted;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.skyblock.PurseChanged;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class DianaLootTest {
    private long now = 1750000000000L;
    private ReplayHarness game;
    private Values values;
    private final List<Map<String, Object>> drops = new ArrayList<>(), coins = new ArrayList<>(), goals = new ArrayList<>();

    @BeforeEach
    void setup(@TempDir Path path) {
        var module = new GeneratedModule().modules().getFirst();
        var only = new ModuleDescriptor(module.id(), module.dependsOn(), module.features().stream()
                .filter(f -> f.id().equals(Id.of("world.diana_loot"))).toList());
        game = ReplayHarness.withServices(path, () -> Instant.ofEpochMilli(now), only);
        values = game.kernel().services().get(Values.class);
        game.prices().lowestBin("GRIFFIN_FEATHER", 500).lowestBin("ANCIENT_CLAW", 10);
        game.services().triggers().listen(Id.of("world.diana_loot_drop"), drops::add);
        game.services().triggers().listen(Id.of("world.diana_loot_coins"), coins::add);
        game.services().triggers().listen(Id.of("world.diana_loot_goal"), goals::add);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        location("hub");
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void location(String mode) {
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, mode, null));
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/17/26 mini1A"))));
    }

    private void chat(String line, String... hover) {
        game.accept(new Facts.Chat(GameText.of(line), false, List.of(hover)));
    }

    private void dig() { chat("You dug out a Griffin Burrow! (1/4)"); }
    private MobDied death() {
        var death = new MobDied(1, "Minos Hunter", OptionalLong.empty(), List.of(), true);
        game.kernel().events().post(death);
        return death;
    }
    private void kill() {
        game.kernel().events().post(new KillCredited(death(), KillCredited.Proof.HIT));
    }
    /** Every creature's kill opens the window for its loot, not only the ones with a rare drop. */
    @Test
    void aHarpyKillCountsItsLoot() {
        dig();
        now += 120_000;
        game.ticks(20);
        pickup();
        game.ticks(20);
        long before = value("profit");
        var harpy = new MobDied(1, "Exalted Harpy", OptionalLong.empty(), List.of(), true);
        game.kernel().events().post(harpy);
        game.kernel().events().post(new KillCredited(harpy, KillCredited.Proof.HIT));
        pickup();
        game.ticks(20);
        assertEquals(before + 500, value("profit"));
    }

    private void pickup() {
        game.kernel().events().post(new ItemGained("GRIFFIN_FEATHER", "GRIFFIN_FEATHER", "Griffin Feather", 1));
    }
    private void sack() {
        chat("[Sacks] +2 items. (Last 20s.)", "+2 Ancient Claw (Combat Sack)");
    }
    private long value(String key) {
        return values.get(ValueKey.of("world.diana_loot_" + key, Long.class)).orElse(0L);
    }

    private void huntTenMinutes() {
        for (int i = 0; i < 21; i++) {
            dig();
            now += 30_000;
            game.ticks(20);
        }
    }

    /** The pause holds coins, drops, burrows and time. What dropped is still told. */
    @Test
    void aPauseOfTheTrackersHoldsTheProfit() {
        dig();
        pickup();
        huntTenMinutes();
        long profit = value("profit"), burrows = value("burrows"), hourly = value("per_hour");
        assertEquals(500, profit);
        game.services().trackers().setPaused(true);
        now += 10_000;
        dig();
        pickup();
        now += 30_000;
        game.ticks(20);
        assertEquals(List.of(profit, burrows), List.of(value("profit"), value("burrows")));
        assertTrue(hourly > 0);
        assertEquals(hourly, value("per_hour"));
        assertEquals(2, drops.size());
        game.services().trackers().setPaused(false);
        now += 5_000;
        dig();
        pickup();
        game.ticks(20);
        assertEquals(1000, value("profit"));
        assertEquals(burrows + 1, value("burrows"));
    }

    /** Hypixel keeps today's Looting VII as looting_new; the old id has no orders. */
    @Test
    void aLootingBookCountsUnderItsNewId() {
        game.prices().lowestBin("ENCHANTMENT_LOOTING_NEW_7", 9000);
        dig();
        game.kernel().events().post(new ItemGained("ENCHANTED_BOOK", "ENCHANTMENT_LOOTING_NEW_7", "Enchanted Book", 1));
        game.ticks(20);
        assertEquals("Looting VII", drops.getFirst().get("item"), drops.toString());
        assertEquals(9000, value("profit"));
    }

    /** Ten players hunt on the same Hub: their mobs die in sight all the time. */
    @Test
    void anotherPlayersKillIsNeitherTimeNorMoney() {
        dig();
        now += 10000;
        death();
        pickup();
        game.kernel().events().post(new PurseChanged(0, 50000));
        now += 2000;
        sack();
        assertEquals(0, value("profit"));
        assertEquals(List.of(), drops);
        assertEquals(List.of(), coins);
    }

    @Test
    void aLootShareFromAnotherPlayersKillStillCountsInTheSack() {
        dig();
        now += 10000;
        death();
        game.services().triggers().fire(Id.of("fishing.lootshare_received"), Map.of());
        now += 8000;
        sack();
        assertEquals(20, value("profit"));
    }

    @Test
    void aBowKillCreditedLateKeepsItsCoinsAndPickups() {
        dig();
        now += 10000;
        var death = death();
        pickup();
        game.kernel().events().post(new PurseChanged(0, 50000));
        now += 900;
        game.kernel().events().post(new KillCredited(death, KillCredited.Proof.COMBAT_XP));
        assertEquals(50500, value("profit"));
        assertEquals(1, drops.size());
        assertEquals("scavenger", coins.getLast().get("kind"));
    }

    @Test
    void aSaleRightAfterAKillIsNoScavenger() {
        dig();
        now += 10000;
        kill();
        chat("You collected 90,000 coins from selling Hyperion to Alex in an auction!");
        game.kernel().events().post(new PurseChanged(0, 90000));
        game.accept(new Facts.MenuOpened(1, GameText.of("Bazaar"), 54));
        game.kernel().events().post(new PurseChanged(0, 40000));
        game.accept(new Facts.MenuClosed(1));
        game.kernel().events().post(new PurseChanged(0, 30000));
        assertEquals(0, value("profit"));
        assertEquals(List.of(), coins);
    }

    @Test
    void digToProfit() {
        assertTrue(values.get(CARD).isEmpty());
        game.kernel().settings().set(GOAL, 1400L);
        dig();
        assertEquals(1, values.get(CARD).orElseThrow().burrows());
        chat("Wow! You dug out 1,000 coins!");
        game.kernel().events().post(new PurseChanged(0, 1000));
        game.services().triggers().fire(Id.of("drop.rare"), Map.of("item", "Griffin Feather", "count", 1));
        pickup();
        assertEquals(1500, value("profit"));
        assertEquals(1, drops.size());
        assertEquals(1, coins.size());
        assertEquals(1, goals.size());
        now += 6000;
        dig();
        pickup();
        game.kernel().events().post(new PurseChanged(1000, 3000));
        now += 2000;
        game.ticks(20);
        kill();
        sack();
        game.kernel().events().post(new PurseChanged(3000, 53000));
        assertEquals(54020, value("profit"));
        assertEquals(27010, value("per_burrow"));
        assertEquals(3, drops.size());
        assertEquals("sack", drops.getLast().get("source"));
        assertEquals(1, goals.size());
        assertEquals("scavenger", coins.getLast().get("kind"));
        assertEquals(2, values.get(CARD).orElseThrow().summary().rows().size());
        now += 130000;
        game.ticks(20);
        assertEquals(0, value("per_hour"), "one good drop in the first minutes says nothing about an hour");
        huntTenMinutes();
        now += 130000;
        game.ticks(20);
        long rate = value("per_hour");
        assertTrue(rate > 0);
        now += 600000;
        game.ticks(20);
        assertEquals(rate, value("per_hour"));
        assertTrue(values.get(RECENT).isEmpty());
    }

    @Test
    void baselineAndReset() {
        dig();
        kill();
        pickup();
        sack();
        assertEquals(520, value("profit"));
        location("mining_3");
        location("hub");
        pickup();
        sack();
        assertEquals(2, drops.size());
        assertEquals(520, value("profit"));
        game.kernel().settings().set(SCOPE, "session");
        game.kernel().services().get(Trackers.class).tracker(Id.of("diana_loot")).resetSession();
        game.ticks(20);
        assertEquals(0, value("profit"));
        assertEquals(520, value("term_profit"));
        assertTrue(values.get(CARD).isEmpty());
    }

    @Test
    void off() {
        var ritual = values.publish(DianaCreatures.RITUAL);
        ritual.set(false);
        dig();
        kill();
        pickup();
        sack();
        chat("Wow! You dug out 750 coins!");
        ritual.clear();
        assertTrue(drops.isEmpty());
        assertTrue(coins.isEmpty());
        assertEquals(0, value("burrows"));
        assertTrue(values.get(CARD).isEmpty());
        ritual.close();
    }

    @Test
    void sharedAndShards() {
        game.services().triggers().fire(Id.of("fishing.lootshare_received"), Map.of());
        pickup();
        assertEquals(true, drops.getFirst().get("lootshare"));
        assertTrue(values.get(CARD).isEmpty());
        dig();
        for (String id : List.of("SHARD_HARPY", "SHARD_OTHER"))
            game.services().triggers().fire(Id.of("foraging.shard_gained"),
                    Map.of("id", id, "count", 2, "source", "loot_share"));
        assertEquals(2, drops.size());
        assertEquals(2, values.get(CARD).orElseThrow().summary().unknown());
        game.prices().lowestBin("SHARD_HARPY", 123);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertEquals(746, value("profit"));
        game.kernel().settings().set(LOOT_SHARE, false);
        pickup();
        assertEquals(2, drops.size());
    }

    /** SBO 6ad47821: treasure is dug out, also right after a loot share. */
    @Test
    void dugOutTreasureIsNeverShared() {
        game.kernel().settings().set(LOOT_SHARE, false);
        game.services().triggers().fire(Id.of("fishing.lootshare_received"), Map.of());
        game.kernel().events().post(new ItemGained("BRAIDED_GRIFFIN_FEATHER", "BRAIDED_GRIFFIN_FEATHER",
                "Braided Griffin Feather", 1));
        assertEquals(false, drops.getFirst().get("lootshare"));
        pickup();
        assertEquals(1, drops.size());
    }

    @Test
    void delayedCoinLineAndCrown() {
        dig();
        game.kernel().events().post(new PurseChanged(0, 750));
        now += 500;
        chat("Wow! You dug out 750 coins!");
        now += 2000;
        game.ticks(20);
        assertEquals(750, value("profit"));
        assertEquals(1, coins.size());
        var balance = values.publish(ValueKey.of("diana.crown_coins", Long.class));
        var percent = values.publish(ValueKey.of("diana.crown_percent", Double.class));
        balance.set(100L);
        percent.set(1.0);
        chat("Wow! You dug out 750 coins!");
        assertEquals("crown", coins.getLast().get("kind"));
        assertEquals(750, value("crown_coins"));
        assertEquals(750, value("profit"));
        game.kernel().settings().set(CROWN, true);
        assertEquals(1500, value("profit"));
        percent.close();
        balance.close();
    }

    @Test
    void sackReceiptsAndConversion() {
        kill();
        game.services().triggers().fire(Id.of("drop.rare"), Map.of("item", "Ancient Claw", "count", 2));
        sack();
        assertEquals(1, drops.size());
        chat("[Sacks] +158 items. (Last 20s.)", "+158 Ancient Claw (Combat Sack)");
        game.prices().lowestBin("ENCHANTED_ANCIENT_CLAW", 2000);
        chat("[Sacks] +1 item, -160 items. (Last 7s.)",
                "+1 Enchanted Ancient Claw (Combat Sack)", "-160 Ancient Claw (Combat Sack)");
        assertEquals(2000, value("profit"));
        assertEquals(2, drops.size());
    }

    private void enchantedClaws(String line, String... hover) {
        game.prices().lowestBin("ENCHANTED_ANCIENT_CLAW", 2000);
        chat("[Sacks] +1600 items. (Last 20s.)", "+1600 Ancient Claw (Combat Sack)");
        assertEquals(16000, value("profit"));
        chat(line);
        now += 8000;
        kill();
        chat("[Sacks] +11 items. (Last 7s.)", hover);
    }

    /** Source of the case: SBO SupercraftClawsTest.kt. */
    @Test
    void supercraftedClawsAreNoDrop() {
        kill();
        enchantedClaws("You Supercrafted Enchanted Ancient Claw x10!",
                "+10 Enchanted Ancient Claw (Combat Sack)", "-1600 Ancient Claw (Combat Sack)");
        assertEquals(20000, value("profit"));
        assertEquals(1, drops.size());
        // Answered once: the next one is loot again.
        now += 11000;
        kill();
        chat("[Sacks] +1 item. (Last 7s.)", "+1 Enchanted Ancient Claw (Combat Sack)");
        assertEquals(22000, value("profit"));
    }

    @Test
    void aDropBesideTheSupercraftStillCounts() {
        kill();
        enchantedClaws("You Supercrafted Enchanted Ancient Claw x10!",
                "+11 Enchanted Ancient Claw (Combat Sack)", "-1600 Ancient Claw (Combat Sack)");
        assertEquals(22000, value("profit"));
        assertEquals(2, drops.size());
    }

    @Test
    void supercraftedClawsInTheInventoryDoNotSwallowALaterDrop() {
        kill();
        game.prices().lowestBin("ENCHANTED_ANCIENT_CLAW", 2000);
        chat("You Supercrafted Enchanted Ancient Claw x10!");
        game.kernel().events().post(new InventoryShifted(Map.of("ENCHANTED_ANCIENT_CLAW", 10)));
        now += 8000;
        kill();
        game.kernel().events().post(new ItemGained("ENCHANTED_ANCIENT_CLAW", "ENCHANTED_ANCIENT_CLAW", "Enchanted Ancient Claw", 1));
        assertEquals(2000, value("profit"));
        assertEquals(1, drops.size());
    }

    @Test
    void supercraftedClawsShownBetweenFightsDoNotSwallowALaterDrop() {
        kill();
        chat("[Sacks] +320 items. (Last 20s.)", "+320 Ancient Claw (Combat Sack)");
        game.prices().lowestBin("ENCHANTED_ANCIENT_CLAW", 2000);
        now += 31000;
        chat("You Supercrafted Enchanted Ancient Claw!");
        chat("[Sacks] +1 item, -160 items. (Last 7s.)",
                "+1 Enchanted Ancient Claw (Combat Sack)", "-160 Ancient Claw (Combat Sack)");
        assertEquals(3600, value("profit"));
        kill();
        game.kernel().events().post(new ItemGained("ENCHANTED_ANCIENT_CLAW", "ENCHANTED_ANCIENT_CLAW", "Enchanted Ancient Claw", 1));
        assertEquals(5600, value("profit"));
    }

    @Test
    void crownCoinsAreNoProfitWithoutAnAuctionHouse() {
        var balance = values.publish(ValueKey.of("diana.crown_coins", Long.class));
        balance.set(100L);
        game.kernel().settings().set(CROWN, true);
        dig();
        chat("Wow! You dug out 750 coins!");
        assertEquals(750, value("profit"));
        game.prices().valuation(Valuation.NPC);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertEquals(0, value("profit"));
        assertEquals(750, value("crown_coins"));
        balance.close();
    }

    private void rare(String item) {
        game.services().triggers().fire(Id.of("drop.rare"), Map.of("item", item, "count", 1));
    }

    @Test
    void theArchfiendHelmetDoublesAndDeletes() {
        dig();
        rare("Griffin Feather");
        chat("WOMP WOMP! You just DELETED a Griffin Feather!");
        assertEquals(0, value("profit"));
        assertTrue(values.get(CARD).orElseThrow().summary().rows().isEmpty());
        rare("Griffin Feather");
        chat("JACKPOT! You just DOUBLED a Griffin Feather!");
        assertEquals(1000, value("profit"));
        // The two feathers arrive, as one stack or one by one.
        game.kernel().events().post(new ItemGained("GRIFFIN_FEATHER", "GRIFFIN_FEATHER", "Griffin Feather", 2));
        assertEquals(1000, value("profit"));
        rare("Griffin Feather");
        chat("JACKPOT! You just DOUBLED a Griffin Feather!");
        pickup();
        pickup();
        assertEquals(2000, value("profit"));
        // Sacks and the inventory show what is left, so a line without a drop line changes nothing.
        chat("JACKPOT! You just DOUBLED a Griffin Feather!");
        chat("JACKPOT! You just DOUBLED a Prismarine Crystals x32!");
        now += 3000;
        rare("Griffin Feather");
        now += 3000;
        chat("WOMP WOMP! You just DELETED a Griffin Feather!");
        assertEquals(2500, value("profit"));
        game.kernel().events().post(new MobsUpdated(List.of(), "Name"));
        game.prices().lowestBin("DYE_MYTHOLOGICAL", 7000);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        chat("WOW! [MVP+] Name found a Mythological Dye!");
        chat("Miraculously, this item was DOUBLED by their High Class Archfiend Helmet!");
        assertEquals(16500, value("profit"));
    }

    @Test
    void onlyOurDye() {
        game.kernel().events().post(new MobsUpdated(List.of(), "Name"));
        chat("WOW! [MVP+] AnotherName found a Mythological Dye!");
        assertTrue(drops.isEmpty());
        chat("WOW! [MVP+] Name found a Mythological Dye!");
        chat("Oh! You just dug out a Myth the Fish! (+68✯ Magic Find)");
        assertEquals(2, drops.size());
        assertEquals("DYE_MYTHOLOGICAL", drops.getFirst().get("id"));
        assertEquals("MYTH_THE_FISH", drops.getLast().get("id"));
    }

    /** SkyHanni-REPO DianaDrops.json: the item is DYE_MYTHOLOGICAL. */
    @Test
    void theDyeHasAPriceAndCountsOnce() {
        game.prices().lowestBin("DYE_MYTHOLOGICAL", 9000);
        game.kernel().events().post(new MobsUpdated(List.of(), "Name"));
        dig();
        chat("WOW! [MVP+] Name found a Mythological Dye!");
        game.kernel().events().post(new ItemGained("DYE_MYTHOLOGICAL", "DYE_MYTHOLOGICAL", "Mythological Dye", 1));
        assertEquals(1, drops.size(), drops.toString());
        assertEquals("Mythological Dye", drops.getFirst().get("item"));
        assertEquals(9000, value("profit"));
    }

    @Test
    void aDyeOnlyPickedUpCounts() {
        dig();
        game.kernel().events().post(new ItemGained("DYE_MYTHOLOGICAL", "DYE_MYTHOLOGICAL", "Mythological Dye", 1));
        assertEquals("DYE_MYTHOLOGICAL", drops.getFirst().get("id"));
    }

    @Test
    void anOlderSaveOfTheDyeGetsItsPrice() {
        var summary = DianaLootBook.decode("v1,1,0,0,0,MYTHOLOGICAL_DYE,1").summary(
                id -> DianaDrops.price(id, key -> key.equals("DYE_MYTHOLOGICAL")
                        ? OptionalDouble.of(9000) : OptionalDouble.empty()), false);
        assertEquals(9000, summary.profit());
        assertEquals("Mythological Dye", DianaDrops.title(summary.rows().getFirst().id()));
    }

    private void profile(String name, int id) {
        chat("You are playing on profile: " + name);
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + id);
    }

    @Test
    void worthSurvivesMissingPrices() {
        var tracker = game.kernel().services().get(Trackers.class).tracker(TRACKER);
        String key = StreakBook.term(now) + "worth";
        dig();
        pickup();
        assertEquals("v1,500,market,0", tracker.label(key).orElseThrow());
        game.prices().valuation(Valuation.NPC);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        pickup();
        assertEquals("v1,500,market,0", tracker.label(key).orElseThrow());
        game.prices().npc("GRIFFIN_FEATHER", 20);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        dig();
        assertEquals("v1,40,npc,0", tracker.label(key).orElseThrow());
    }

    @Test
    void electionStartsANewWorth() {
        var tracker = game.kernel().services().get(Trackers.class).tracker(TRACKER);
        now = SkyblockCalendar.startOf(421, new SkyblockDate(SkyblockDate.Season.LATE_SPRING, 27))
                .toEpochMilli() - 1;
        dig();
        pickup();
        now++;
        dig();
        chat("Wow! You dug out 750 coins!");
        assertEquals("v1,500,market,0", tracker.label("t420.worth").orElseThrow());
        assertEquals("v1,750,market,0", tracker.label("t421.worth").orElseThrow());
    }

    @Test
    void profilesAndTermLabels() {
        profile("Apple", 1);
        dig();
        pickup();
        profile("Banana", 2);
        pickup();
        assertEquals(0, value("profile_profit"));
        assertTrue(values.get(CARD).isEmpty());
        dig();
        chat("Wow! You dug out 750 coins!");
        profile("Apple", 1);
        assertEquals(500, value("profile_profit"));
        assertTrue(values.get(CARD).isEmpty());
        String old = StreakBook.term(now);
        now += 446400000L;
        dig();
        assertEquals(0, value("term_profit"));
        assertEquals(500, value("profile_profit"));
        var tracker = game.kernel().services().get(Trackers.class).tracker(Id.of("diana_loot"));
        assertTrue(tracker.label(old + "loot").isPresent());
    }

    private void wear() {
        game.session().values().publish(io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues.ARMOR_HELMET).set(
                io.github.maltenn.skyblockultimate.domain.item.ItemReader.read(Map.of("id",
                        io.github.maltenn.skyblockultimate.api.skyblock.HelmetDrops.HELMET), "Hat", List.of(), 1).orElseThrow());
    }

    @Test
    void aDeletedDyeIsNotLootAndADoubledOneIsTwo() {
        game.kernel().events().post(new MobsUpdated(List.of(), "Name"));
        wear();
        chat("WOW! [MVP+] Name found a Mythological Dye!");
        chat("Tragically, this item was DELETED by their High Class Archfiend Helmet!");
        game.ticks(30);
        assertTrue(drops.isEmpty());
        chat("WOW! [MVP+] Name found a Mythological Dye!");
        chat("Miraculously, this item was DOUBLED by their High Class Archfiend Helmet!");
        assertEquals(1, drops.size());
        assertEquals(2L, ((Number) drops.getFirst().get("count")).longValue());
    }

    /** The drop is told after its fate, so the helmet's own line changes nothing more. */
    @Test
    void aDropTheHelmetSettledIsCountedOnce() {
        var gambles = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("world.diana_loot_gamble"), gambles::add);
        wear();
        dig();
        game.services().triggers().fire(Id.of("drop.rare"), Map.of("item", "Griffin Feather", "count", 2, "doubled", true));
        chat("JACKPOT! You just DOUBLED a Griffin Feather!");
        assertEquals(1000, value("profit"));
        // One by one, or as one stack.
        pickup();
        pickup();
        assertEquals(1000, value("profit"));
        game.services().triggers().fire(Id.of("drop.rare"), Map.of("item", "Griffin Feather", "count", 2, "doubled", true));
        game.kernel().events().post(new ItemGained("GRIFFIN_FEATHER", "GRIFFIN_FEATHER", "Griffin Feather", 2));
        assertEquals(2000, value("profit"));
        game.services().triggers().fire(Id.of("drop.deleted"), Map.of("item", "Griffin Feather", "count", 1));
        chat("WOMP WOMP! You just DELETED a Griffin Feather!");
        assertEquals(2000, value("profit"));
        assertEquals(List.of("doubled", "doubled", "deleted"), gambles.stream().map(g -> g.get("result")).toList());
        assertEquals(List.of(1L, 1L, 1L), gambles.stream().map(g -> g.get("count")).toList());
    }

    @Test
    void aDyeTheHelmetStillHoldsIsLootWhenYouWarpAway() {
        game.kernel().events().post(new MobsUpdated(List.of(), "Name"));
        wear();
        chat("WOW! [MVP+] Name found a Mythological Dye!");
        assertTrue(drops.isEmpty());
        game.warp("mini2", "mining_3", "Apple", "00000000-0000-0000-0000-000000000001");
        assertEquals(1, drops.size());
    }

    @Test
    void theSumOverAllActivitiesGetsCoinsAtTheirPrice() {
        dig();
        pickup();
        game.ticks(20);
        var tracker = game.kernel().services().get(io.github.maltenn.skyblockultimate.api.track.Trackers.class).tracker(DianaLoot.TRACKER);
        assertEquals(500, tracker.total("value"));
        assertEquals(value("profit"), Math.round(tracker.total("value")));
    }
}
