package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.item.ItemLost;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.SkillXpGained;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.FixedPrices;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FishingProfitTest {
    private Instant now = Instant.EPOCH;
    private ReplayHarness replay;
    private Values values;

    @BeforeEach
    void start(@TempDir Path folder) {
        replay = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        replay.accept(new Facts.HypixelHello("PRODUCTION"));
        replay.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        values = replay.kernel().services().get(Values.class);
        replay.prices().name("RAW_FISH", "Raw Fish").npc("RAW_FISH", 10).npc("DIRT", 9999);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), replay.errors());
    }

    private void chat(String line) {
        replay.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void pickup(String id, String name, int count) {
        replay.kernel().events().post(new ItemGained(id, id, name, count));
    }

    private void profit(long expected) {
        assertEquals(expected, values.get(FishingTracker.PROFIT).orElseThrow());
    }

    @Test
    void usesBestLiquidPriceThenMedianNeverSingleListing() {
        FixedPrices prices = replay.prices().bazaar("RAW_FISH", 100, 8).averageBin("RAW_FISH", 500, 500);
        assertEquals(10, FishingProfit.price(prices, "RAW_FISH"));
        prices.bazaar("RAW_FISH", 100, 12);
        assertEquals(12, FishingProfit.price(prices, "RAW_FISH"));
        prices.lowestBin("BABY_YETI;4", 1);
        assertEquals(0, FishingProfit.price(prices, "BABY_YETI;4"));
        prices.averageBin("BABY_YETI;4", 900, 800);
        assertEquals(900, FishingProfit.price(prices, "BABY_YETI;4"));
    }

    @Test
    void onlyFishingItemsInsideReelWindowAndNoDuplicateFromLateChat() {
        var hook = values.publish(SkyblockValues.BOBBER_TENTHS);
        hook.set(8L);
        pickup("RAW_FISH", "Raw Fish", 3);
        profit(0);
        hook.clear();
        hook.set(0L); // recast before the item arrives
        pickup("DIRT", "Dirt", 1);
        pickup("RAW_FISH", "Raw Fish", 2);
        chat("You caught 2x Raw Fish!");
        profit(20);
        now = now.plusSeconds(2);
        pickup("RAW_FISH", "Raw Fish", 1);
        profit(20);
    }

    @Test
    void visibleDeathMustMatchAnOutstandingCatch() {
        chat("You hear a massive rumble as Thunder emerges.");
        now = now.plusSeconds(20);
        death(12, "Zombie");
        pickup("RAW_FISH", "Raw Fish", 1);
        profit(0);
        death(13, "Thunder");
        replay.prices().averageBin("THUNDER_SHARDS", 45, 40);
        pickup("THUNDER_SHARDS", "Thunder Shards", 2);
        profit(90);
        now = now.plusSeconds(3);
        death(13, "Thunder");
        pickup("RAW_FISH", "Raw Fish", 1);
        profit(90);
    }

    @Test
    void theDeathOfACorruptedCreatureCounts() {
        chat("You hear a massive rumble as Thunder emerges.");
        now = now.plusSeconds(20);
        death(13, "aCorrupted Thundera");
        replay.prices().averageBin("THUNDER_SHARDS", 45, 40);
        pickup("THUNDER_SHARDS", "Thunder Shards", 2);
        profit(90);
    }

    private void death(int id, String name) {
        replay.accept(new Facts.Entities("Me", 0, 64, 0, List.of(new Facts.SeenEntity(id,
                Facts.SeenEntity.NAME_TAG, "[Lv90] " + name + " 0/2,000\u2764", 1, 65, 1, 0.5, 1.975))));
    }

    @Test
    void xpRequiresRecentCreatureAndIsConsumed() {
        var empty = OptionalDouble.empty();
        var xp = new SkillXpGained("Fishing", 12, empty, empty, empty);
        replay.kernel().events().post(xp);
        pickup("RAW_FISH", "Raw Fish", 1);
        chat("You caught a Sea Walker.");
        pickup("RAW_FISH", "Raw Fish", 1);
        profit(0);
        now = now.plusSeconds(8);
        replay.kernel().events().post(xp);
        pickup("RAW_FISH", "Raw Fish", 1);
        now = now.plusSeconds(4);
        replay.kernel().events().post(xp);
        pickup("RAW_FISH", "Raw Fish", 1);
        profit(10);
    }

    @Test
    void namedLootPartialStacksThresholdAndRanking() {
        var fired = new ArrayList<Map<String, Object>>();
        replay.services().triggers().listen(Id.of("fishing.valuable_catch"), fired::add);
        replay.kernel().settings().set(FishingTracker.CATCH_VALUE, 40L);
        chat("Player: You caught 500 Coins!");
        chat("GOOD CATCH! You caught 4x Raw Fish!");
        pickup("RAW_FISH", "Raw Fish", 1);
        pickup("RAW_FISH", "Raw Fish", 3);
        chat("\uE025 GREAT CATCH! You caught 1,003 Coins!");
        replay.prices().npc("SPONGE", 20).npc("INK_SACK", 9);
        pickup("SPONGE", "Sponge", 1);
        pickup("INK_SACK", "Ink", 1);
        pickup("SPONGE", "Sponge", 2);
        profit(1112);
        assertEquals(List.of(Map.of("item", "Coins", "count", 1003, "value", 1003L)), fired);
        assertEquals("Coins 1k \u00B7 Sponge 60 \u00B7 Raw Fish 40", values.get(FishingTracker.TOP).orElseThrow());
        String panel = FishingTracker.content(values::get).toString();
        assertTrue(panel.contains("Profit") && panel.contains("1.1k"));
        assertTrue(panel.indexOf("Top earners") < panel.indexOf("Catches"));
    }

    @Test
    void activeHourResetAndProfileStorage() {
        String first = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16";
        chat(first);
        chat("You caught a Raw Fish!");
        now = now.plusSeconds(60);
        chat("You caught a Raw Fish!");
        assertEquals(1200L, values.get(Id.of("fishing.profit_per_hour")).orElseThrow());
        replay.services().trackers().tracker(Id.of("fishing_profit")).resetSession();
        replay.ticks(100);
        profit(0);
        assertTrue(values.get(FishingTracker.TOP).isEmpty());
        assertEquals(20L, values.get(FishingTracker.LIFETIME).orElseThrow());
        chat("Profile ID: 891d6a3b-23ea-4541-80b5-771facc73b17");
        pickup("RAW_FISH", "Raw Fish", 1);
        profit(0);
        assertEquals(0L, values.get(FishingTracker.LIFETIME).orElseThrow());
        chat(first);
        assertEquals(20L, values.get(FishingTracker.LIFETIME).orElseThrow());
    }

    private void valuation(Valuation next) {
        replay.prices().valuation(next);
        replay.kernel().events().post(new PricesUpdated(PricesUpdated.Source.VALUATION));
    }

    @Test
    void npcPricesFollowTheProfileAndWhatWasBookedStays() {
        replay.prices().bazaar("RAW_FISH", 100, 12);
        chat("You caught a Raw Fish!");
        profit(12);
        valuation(Valuation.NPC);
        profit(12);
        chat("You caught a Raw Fish!");
        profit(22);
        valuation(Valuation.MARKET);
        chat("You caught a Raw Fish!");
        profit(34);
        assertEquals(0L, values.get(FishingTracker.UNPRICED).orElseThrow());
        assertTrue(!FishingTracker.content(values::get).toString().contains("+"));
    }

    @Test
    void aCatchWithoutAnNpcPriceIsUnknownNotZero() {
        replay.prices().averageBin("BABY_YETI;4", 900, 800);
        valuation(Valuation.NPC);
        assertEquals(0, FishingProfit.price(replay.prices(), "BABY_YETI;4"));
        chat("A Squid appeared.");
        var hook = values.publish(SkyblockValues.BOBBER_TENTHS);
        hook.set(8L);
        hook.clear();
        pickup("BABY_YETI;4", "Baby Yeti", 1);
        assertEquals(1L, values.get(FishingTracker.UNPRICED).orElseThrow());
        assertTrue(!FishingTracker.content(values::get).toString().contains("Profit"), "nothing known, so no coin row");
        chat("You caught 20 Coins!");
        assertTrue(FishingTracker.content(values::get).toString().contains("20+"));
        assertEquals(20L, values.get(Id.of("fishing.area_coins")).orElseThrow());
        assertTrue(FishingAreas.content(values::get).toString().contains("20+"));
    }

    @Test
    void aWarpWithALateProfileKeepsNpcPrices() {
        String id = "691d6a3b-23ea-4541-80b5-771facc73b16";
        replay.prices().bazaar("RAW_FISH", 100, 12);
        valuation(Valuation.NPC);
        replay.warp("mini1", "hub", "Apple", id);
        chat("You caught a Raw Fish!");
        // The warp as the server sends it: a new connection first, the profile lines later.
        replay.accept(new Facts.Connection(true));
        replay.accept(new Facts.HypixelHello("PRODUCTION"));
        replay.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
        chat("You caught a Raw Fish!");
        chat("Profile ID: " + id);
        chat("You caught a Raw Fish!");
        long total = values.get(FishingTracker.LIFETIME).orElseThrow();
        assertTrue(total >= 20 && total % 10 == 0, "only NPC prices: " + total);
    }

    @Test
    void namesCanBeLeftOut() {
        replay.kernel().settings().set(FishingTracker.LEAVE_OUT, "sponge, raw fish");
        replay.prices().bazaar("RAW_FISH", 100, 50);
        chat("GOOD CATCH! You caught 4x Raw Fish!");
        assertEquals(0L, values.get(FishingTracker.PROFIT).orElse(0L));
        replay.kernel().settings().set(FishingTracker.LEAVE_OUT, "sponge");
        chat("GOOD CATCH! You caught 4x Raw Fish!");
        profit(200);
    }

    @Test
    void sumsUpEachKindAndLeavesOneOut() {
        replay.warp("mini1A", "hub", "One", "691d6a3b-23ea-4541-80b5-771facc73b11");
        replay.prices().bazaar("RAW_FISH", 100, 50);
        chat("GOOD CATCH! You caught 4x Raw Fish!");
        assertTrue(values.get(FishingTracker.GROUPS).isEmpty(), "one kind says nothing the profit does not");
        chat("GOOD CATCH! You caught 500 Coins!");
        assertEquals("Coins 500 \u00B7 Fish 200", values.get(FishingTracker.GROUPS).orElseThrow());
        replay.warp("mini2B", "hub", "One", "691d6a3b-23ea-4541-80b5-771facc73b11");
        assertEquals("Coins 500 \u00B7 Fish 200", values.get(FishingTracker.GROUPS).orElseThrow());

        replay.kernel().settings().set(FishingTracker.COUNT_FISH, false);
        chat("GOOD CATCH! You caught 4x Raw Fish!");
        profit(700);
        replay.kernel().settings().set(FishingTracker.COUNT_FISH, true);
        chat("GOOD CATCH! You caught 1x Raw Fish!");
        profit(750);
        replay.warp("mini3A", "hub", "Two", "691d6a3b-23ea-4541-80b5-771facc73b12");
        assertTrue(values.get(FishingTracker.GROUPS).isEmpty(), "another profile");
    }

    /** Feesh ffda0d0: a Charm gives the shards of a sea creature without a catch line. */
    @Test
    void charmedShardsCountForAnOwnCreature() {
        replay.prices().bazaar("SHARD_THUNDER", 900, 700).bazaar("SHARD_HAGGARD", 90, 70);
        chat("CHARM! You charmed the Haggard and received 3 Haggard Shards!");
        profit(0); // nobody fished
        chat("You hear a massive rumble as Thunder emerges.");
        now = now.plusSeconds(20);
        chat("CHARM! You charmed the Thunder and received 2 Thunder Shards!");
        profit(1400);
        pickup("SHARD_THUNDER", "Thunder Shard", 2);
        profit(1400);
    }

    /** Feesh 9a5c695. */
    @Test
    void aSharedShardInTheInventoryIsNoCatch() {
        replay.prices().bazaar("SHARD_THUNDER", 900, 700);
        reel();
        chat("LOOT SHARE You received a Thunder Shard for assisting Finch!");
        pickup("SHARD_THUNDER", "Thunder Shard", 1);
        profit(0);
        reel();
        pickup("SHARD_THUNDER", "Thunder Shard", 1);
        chat("LOOT SHARE You received a Thunder Shard for assisting Finch!");
        profit(0);
    }

    /** Feesh aef380c: worth what the full bottle brings over the empty one. */
    @Test
    void aChargedBottleIsFishingProfit() {
        replay.prices().bazaar("STORM_IN_A_BOTTLE", 900, 700).bazaar("STORM_IN_A_BOTTLE_EMPTY", 90, 70);
        var charged = Map.<String, Object>of("kind", "storm");
        replay.services().triggers().fire(Id.of("fishing.bottle_charged"), charged);
        profit(0); // nobody fished
        reel();
        replay.services().triggers().fire(Id.of("fishing.bottle_charged"), charged);
        profit(630);
        pickup("STORM_IN_A_BOTTLE", "Storm in a Bottle", 1);
        profit(630);
        replay.kernel().settings().set(FishingTracker.COUNT_CREATURES, false);
        replay.services().triggers().fire(Id.of("fishing.bottle_charged"), charged);
        profit(630);
    }

    @Test
    void everyCatchHasItsKind() {
        assertEquals(CatchGroup.FISH, CatchGroup.of("RAW_FISH"));
        assertEquals(CatchGroup.FISH, CatchGroup.of("MAGMA_FISH_GOLD"));
        assertEquals(CatchGroup.FISH, CatchGroup.of("LOTUS_SILVER"));
        assertEquals(CatchGroup.FISH, CatchGroup.of("ENCHANTED_COOKED_PUFFERFISH"));
        assertEquals(CatchGroup.TROPHIES, CatchGroup.of("BULLFROG_GOLD"));
        assertEquals(CatchGroup.TROPHIES, CatchGroup.of("BLOBFISH_BRONZE"));
        assertEquals(CatchGroup.CREATURES, CatchGroup.of("BABY_YETI;4"));
        assertEquals(CatchGroup.SHARDS, CatchGroup.of("SHARD_COD"));
        assertEquals(CatchGroup.GEAR, CatchGroup.of("SLUG_BOOTS"));
        assertEquals(CatchGroup.OTHER, CatchGroup.of("COAL"));
        assertEquals(CatchGroup.OTHER, CatchGroup.of("SOMETHING_NEW"));
    }

    private void sacks(int seconds, String... rows) {
        replay.accept(new Facts.Chat(GameText.of("[Sacks] +9 items. (Last " + seconds + "s.)"), false,
                List.of("Added items:\n" + String.join("\n", rows) + "\n\nThis message can be disabled.")));
    }

    private ValuePublisher<Long> hook;

    private void reel() {
        if (hook == null) hook = values.publish(SkyblockValues.BOBBER_TENTHS);
        hook.set(8L);
        hook.clear();
    }

    @Test
    void whatWentStraightToASackCountsOnce() {
        replay.prices().npc("PRISMARINE_SHARD", 5);
        sacks(30, " +4 Prismarine Shard (Fishing Sack)");
        profit(0); // nobody fished
        reel();
        chat("You caught 2x Raw Cod!");
        pickup("PRISMARINE_SHARD", "Prismarine Shard", 1);
        replay.kernel().events().post(new ItemLost("PRISMARINE_SHARD", "PRISMARINE_SHARD", "Prismarine Shard", 1));
        profit(25);
        now = now.plusSeconds(20);
        sacks(30, " +2 Raw Cod (Fishing Sack)", " +7 Prismarine Shard (Fishing Sack)", " +3 Dirt (Mining Sack)",
                " +1 Fish Bait (Bait Sack)");
        profit(55);
        now = now.plusSeconds(40);
        sacks(30, " +7 Prismarine Shard (Fishing Sack)");
        profit(55); // the last reel was before the time it covers
    }

    @Test
    void aCompactedItemIsNotCountedBesideWhatItWasMadeOf() {
        replay.prices().npc("PRISMARINE_SHARD", 5).npc("ENCHANTED_PRISMARINE_SHARD", 400);
        reel();
        sacks(5, " +3 Prismarine Shard (Fishing Sack)", " +1 Enchanted Prismarine Shard (Fishing Sack)",
                " -80 Prismarine Shard (Fishing Sack)");
        profit(15);
        sacks(5, " +1 Enchanted Prismarine Shard (Fishing Sack)");
        profit(415); // dropped as it is
    }

    /** In the inventory a tick reports what came and what went in any order. */
    @Test
    void aPersonalCompactorMakesNoSecondCatch() {
        replay.prices().npc("PRISMARINE_SHARD", 5).npc("ENCHANTED_PRISMARINE_SHARD", 400);
        reel();
        pickup("PRISMARINE_SHARD", "Prismarine Shard", 2);
        var lost = new ItemLost("PRISMARINE_SHARD", "PRISMARINE_SHARD", "Prismarine Shard", 80);
        pickup("ENCHANTED_PRISMARINE_SHARD", "Enchanted Prismarine Shard", 1);
        replay.kernel().events().post(lost);
        replay.ticks(2);
        profit(10);
        replay.kernel().events().post(lost);
        pickup("ENCHANTED_PRISMARINE_SHARD", "Enchanted Prismarine Shard", 1);
        replay.ticks(2);
        profit(10);
        now = now.plusSeconds(1);
        pickup("ENCHANTED_PRISMARINE_SHARD", "Enchanted Prismarine Shard", 1);
        replay.ticks(2);
        profit(410); // dropped as it is
    }

    @Test
    void sacksFilledFromAMenuAreNotLoot() {
        replay.prices().npc("PRISMARINE_SHARD", 5);
        reel();
        replay.accept(new Facts.MenuOpened(1, GameText.of("Fishing Sack"), 54));
        replay.accept(new Facts.MenuClosed(1));
        sacks(5, " +64 Prismarine Shard (Fishing Sack)");
        profit(0);
        now = now.plusSeconds(20);
        reel();
        replay.accept(new Facts.MenuOpened(2, GameText.of("Pets"), 54));
        replay.accept(new Facts.MenuClosed(2));
        sacks(5, " +4 Prismarine Shard (Fishing Sack)");
        profit(20);
    }

    @Test
    void dropsThatTheListsLeftOutCount() {
        replay.prices().npc("ENCHANTED_COOKED_PUFFERFISH", 1000).npc("FEATHER", 3).npc("ENCHANTED_WOOL", 100);
        reel();
        pickup("ENCHANTED_COOKED_PUFFERFISH", "Enchanted Cooked Pufferfish", 1); // Titanoboa
        replay.ticks(2);
        profit(1000);
        reel();
        pickup("FEATHER", "Feather", 4); // Rider of the Deep
        pickup("ENCHANTED_WOOL", "Enchanted Wool", 1); // Oasis Sheep
        replay.ticks(2);
        profit(1112);
    }

    @Test
    void currentDropsTrophiesAndShardsHaveAValue() {
        replay.prices().averageBin("WATER_HYDRA_HEAD", 100, 100).bazaar("MAGMA_FISH", 9, 6)
                .bazaar("SHARD_THUNDER", 900, 700).npc("FISH_BAIT", 100);
        reel();
        pickup("WATER_HYDRA_HEAD", "Water Hydra Head", 1);
        profit(100);
        pickup("BLOBFISH_SILVER", "Blobfish SILVER", 1);
        profit(148);
        pickup("FISH_BAIT", "Fish Bait", 1); // came back, or shows beside the rod
        profit(148);
        chat("RARE DROP! Thunder Shard (+140% ✯ Magic Find)");
        profit(848);
        now = now.plusSeconds(60);
        chat("You caught x2 Thunder Shards!"); // a net, not a rod
        chat("RARE DROP! Thunder Shard");
        profit(848);
        chat("You hear a massive rumble as Thunder emerges.");
        chat("You caught x2 Thunder Shards!");
        profit(2248);
    }

    @Test
    void baitComesOffTheProfitAndTheArea() {
        var tracker = replay.services().trackers().tracker(FishingProfit.TRACKER);
        reel();
        chat("You caught 500 Coins!");
        tracker.add(FishingProfit.BAIT_USED, 3);
        tracker.add(FishingProfit.BAIT_COST, 120);
        replay.ticks(100);
        profit(500);
        assertEquals(380L, values.get(FishingTracker.NET).orElseThrow());
        assertEquals(380L, values.get(FishingAreas.EARNED).orElseThrow());
        String panel = FishingTracker.content(values::get).toString();
        assertTrue(panel.contains("380") && panel.contains("3 · 120"), panel);
        replay.kernel().settings().set(FishingTracker.BAIT_COSTS, false);
        assertEquals(500L, values.get(FishingTracker.NET).orElseThrow());
        assertTrue(!FishingTracker.content(values::get).toString().contains("Bait used"));
    }

    @Test
    void trophyFishCountAsTheirFilletAndTrashGearAtTheNpc() {
        replay.prices().npc("MAGMA_FISH", 20).npc("SLUG_BOOTS", 5000).averageBin("SLUG_BOOTS", 900_000, 900_000)
                .name("SINGED_POWDER", "Singed Powder").npc("SINGED_POWDER", 1000);
        chat("TROPHY FISH! You caught a Blobfish BRONZE.");
        pickup("BLOBFISH_BRONZE", "Blobfish BRONZE", 1);
        profit(80);
        pickup("SLUG_BOOTS", "Slug Boots", 1);
        profit(5080);
        pickup("OBFUSCATED_FISH_3_BRONZE", "Obfuscated 3 BRONZE", 1); // the other spelling of its id
        profit(13080);
        chat("RARE DROP! Singed Powder (+140% ✯ Magic Find)");
        replay.ticks(40); // a line about the Archfiend helmet could still follow
        profit(14080);
        sacks(30, " +1 Singed Powder (Nether Sack)");
        profit(14080);
    }

    @Test
    void aContestPaysWhoFishedToItsEnd() {
        replay.prices().npc("MIRIA_COUPON", 100).npc("AGATHA_COUPON", 10).bazaar("ESSENCE_FOREST", 3, 2);
        String line = "[NPC] Miria: You reached the LEGENDARY Bracket in my contest!";
        chat(line);
        profit(0); // logs alone
        var fired = new ArrayList<Map<String, Object>>();
        replay.services().triggers().listen(Id.of("fishing.valuable_catch"), fired::add);
        replay.kernel().settings().set(FishingTracker.CATCH_VALUE, 40L);
        reel();
        now = now.plusSeconds(100);
        chat("[MVP+] Someone: " + line);
        profit(0);
        chat(line);
        profit(30 * 100 + 60 * 2);
        assertEquals("Miria's Coupon 3k · Forest Essence 120", values.get(FishingTracker.TOP).orElseThrow());
        assertEquals(List.of(), fired, "a reward is no catch");
        reel();
        pickup("MIRIA_COUPON", "Miria's Coupon", 30); // claimed while the rod is still in use
        profit(3120);
        chat("[NPC] Agatha: You reached the COMMON Bracket in my contest!");
        profit(3120 + 10 * 10 + 10 * 2);
        replay.kernel().settings().set(FishingTracker.LEAVE_OUT, "coupon");
        chat(line);
        profit(3240 + 120);
        replay.kernel().settings().set(FishingTracker.COUNT_OTHER, false);
        chat(line);
        profit(3360);
        now = now.plusSeconds(181);
        replay.kernel().settings().set(FishingTracker.COUNT_OTHER, true);
        chat(line);
        profit(3360);
    }

    @Test
    void aKindLeftOutIsNotTakenBack() {
        reel();
        pickup("RAW_FISH", "Raw Fish", 4);
        profit(40);
        now = now.plusSeconds(20);
        replay.kernel().settings().set(FishingTracker.COUNT_FISH, false);
        reel();
        pickup("RAW_FISH", "Raw Fish", 4);
        sacks(5, " -4 Raw Fish (Fishing Sack)");
        profit(40); // those four were never in it
    }

    @Test
    void aKindLeftOutHasNoMissingPrice() {
        reel();
        valuation(Valuation.NPC);
        replay.kernel().settings().set(FishingTracker.COUNT_CREATURES, false);
        pickup("BABY_YETI;4", "Baby Yeti", 1);
        assertEquals(0L, values.get(FishingTracker.UNPRICED).orElseThrow());
        replay.kernel().settings().set(FishingTracker.COUNT_CREATURES, true);
        pickup("BABY_YETI;4", "Baby Yeti", 1);
        assertEquals(1L, values.get(FishingTracker.UNPRICED).orElseThrow());
    }

    @Test
    void whatCameWhilePausedIsNotTakenBack() {
        reel();
        pickup("RAW_FISH", "Raw Fish", 4);
        now = now.plusSeconds(20);
        var trackers = replay.kernel().services().get(io.github.maltenn.skyblockultimate.api.track.Trackers.class);
        trackers.setPaused(true);
        reel();
        pickup("RAW_FISH", "Raw Fish", 4);
        trackers.setPaused(false);
        sacks(5, " -4 Raw Fish (Fishing Sack)");
        profit(40);
    }
}
