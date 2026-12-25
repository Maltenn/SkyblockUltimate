package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.item.ItemLost;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.Prestige;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.UpgradeCost;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.ItemUsed;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Loot from every source counted once, what fishing uses up, and gear at what it really brings. */
class FishingNetProfitTest {
    private static final String PROFILE = "691d6a3b-23ea-4541-80b5-771facc73b16";
    private Instant now = Instant.parse("2026-12-24T12:00:00Z");
    private ReplayHarness replay;
    private Values values;
    private ValuePublisher<Long> hook;

    @BeforeEach
    void start(@TempDir Path folder) {
        replay = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        replay.kernel().services().register(ItemUpgrades.class, new ItemUpgrades() {
            @Override
            public List<UpgradeCost> salvages(String id) {
                return id.equals("SLUG_BOOTS") || id.equals("TAURUS_HELMET")
                        ? List.of(new UpgradeCost(UpgradeCost.Kind.ESSENCE, "ESSENCE_CRIMSON",
                                id.equals("SLUG_BOOTS") ? 15 : 30)) : List.of();
            }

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
        });
        replay.accept(new Facts.HypixelHello("PRODUCTION"));
        replay.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        values = replay.kernel().services().get(Values.class);
        hook = values.publish(SkyblockValues.BOBBER_TENTHS);
        replay.prices().name("RAW_FISH", "Raw Cod").npc("RAW_FISH", 10)
                .name("ENCHANTED_RAW_FISH", "Enchanted Raw Cod").npc("ENCHANTED_RAW_FISH", 1600)
                .name("ROTTEN_FLESH", "Rotten Flesh").npc("ROTTEN_FLESH", 2)
                .name("WHALE_BAIT", "Whale Bait").npc("WHALE_BAIT", 44).bazaar("WHALE_BAIT", 100, 80)
                .bazaar("MAGMA_FISH", 77, 40).npc("MAGMA_FISH", 20);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), replay.errors());
    }

    private void chat(String line) {
        replay.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void sacks(int seconds, String... hover) {
        replay.accept(new Facts.Chat(GameText.of("[Sacks] +1 item, -1 item. (Last " + seconds + "s.)"), false,
                List.of(hover)));
    }

    private void gained(String id, int count) {
        replay.kernel().events().post(new ItemGained(id, id, id, count));
    }

    private void lost(String id, int count) {
        replay.kernel().events().post(new ItemLost(id, id, id, count));
    }

    private void cast() {
        hook.set(1L);
    }

    private void reel() {
        hook.set(1L);
        hook.clear();
    }

    private void wait(int seconds) {
        now = now.plusSeconds(seconds);
    }

    private static SkyblockItem stack(String id, int count, String... lore) {
        return new SkyblockItem(id, Optional.empty(), BaitReadings.name(id), List.of(lore), count,
                Optional.empty(), "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(),
                Optional.empty(), Map.of());
    }

    private void preview(String bait, int left) {
        replay.kernel().events().post(new InventorySnapshot(
                Map.of(8, stack(bait, Math.min(64, left), "Bait Remaining: " + left))));
    }

    private void menu(String title) {
        replay.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        replay.accept(new Facts.MenuClosed(1));
    }

    private void loot(long expected) {
        assertEquals(expected, values.get(FishingTracker.PROFIT).orElseThrow(), "loot");
    }

    private void costs(long expected) {
        assertEquals(expected, values.get(FishingTracker.COSTS).orElseThrow(), "costs");
        assertEquals(values.get(FishingTracker.PROFIT).orElseThrow() - expected,
                values.get(FishingTracker.NET).orElseThrow(), "profit");
    }

    private Tracker tracker() {
        return replay.services().trackers().tracker(Id.of("fishing_profit"));
    }

    private String card() {
        return FishingTracker.content(values::get).toString();
    }

    @Test
    void trophyFishCountAtTheirFilletOnce() {
        chat("\uE02A TROPHY FISH! You caught Blobfish BRONZE!");
        loot(4 * 40);
        gained("BLOBFISH_BRONZE", 1);
        sacks(20, "Added items:\n  +1 Blobfish BRONZE (Trophy Fishing Sack)");
        loot(160);
        chat("\uE02A TROPHY FISH! You caught a Lavahorse SILVER x2!");
        loot(160 + 2 * 16 * 40);
        gained("LAVA_HORSE_SILVER", 2);
        loot(1440);
        // An id alone, before its line.
        wait(5);
        reel();
        gained("OBFUSCATED_FISH_1_BRONZE", 1);
        loot(1440 + 16 * 40);
        chat("\uE02A TROPHY FISH! You caught an Obfuscated 1 BRONZE!");
        loot(2080);
    }

    @Test
    void trophyFishFollowNpcPrices() {
        replay.prices().valuation(Valuation.NPC);
        chat("TROPHY FISH! You caught a Moldfin SILVER.");
        int fillet = TrophyInventory.fillet("MOLDFIN_SILVER");
        assertTrue(fillet > 0);
        loot(fillet * 20L);
    }

    @Test
    void everyTrophyFishHasOneId() {
        for (var fish : TrophyCatalog.all()) {
            for (TrophyTier tier : TrophyTier.values()) {
                String id = TrophyInventory.id(fish.name() + " " + tier).orElseThrow();
                assertEquals(id, TrophyInventory.id(id).orElseThrow());
                assertEquals(fish.fillet().get(tier.ordinal()), TrophyInventory.fillet(id));
            }
        }
        assertEquals("LAVA_HORSE_GOLD", TrophyInventory.id("Lavahorse GOLD").orElseThrow());
        assertEquals("OBFUSCATED_FISH_3_GOLD", TrophyInventory.id("Obfuscated 3 GOLD").orElseThrow());
        assertEquals("STEAMING_HOT_FLOUNDER_GOLD", TrophyInventory.id("Steaming-Hot Flounder GOLD").orElseThrow());
    }

    @Test
    void theRecordedSackMessage() {
        // Live recording 2026-12-17, 15:46.
        cast();
        wait(4);
        reel();
        sacks(21, "Added items:\n  +9 Raw Cod (Fishing Sack, Fishing Sack)\n  +1 Whale Bait (Bait Sack)\n\n"
                        + "This message can be disabled in the settings.",
                "Removed items:\n  -4 Whale Bait (Bait Sack)\n\nThis message can be disabled in the settings.");
        loot(90);
        costs(300);
    }

    @Test
    void sackLootNamedByChatOrInventoryCountsOnce() {
        reel();
        chat("GOOD CATCH! You caught 4x Raw Cod!");
        gained("RAW_FISH", 4);
        loot(40);
        wait(15);
        sacks(20, "Added items:\n  +10 Raw Cod (Fishing Sack)");
        loot(100);
        cast();
        sacks(5, "Added items:\n  +3 Raw Cod (Fishing Sack)");
        loot(130);
    }

    @Test
    void sackMessagesNeedFishingAndNoMenu() {
        sacks(30, "Added items:\n  +500 Raw Cod (Fishing Sack)");
        loot(0);
        reel();
        wait(60);
        sacks(30, "Added items:\n  +500 Raw Cod (Fishing Sack)");
        loot(0);
        reel();
        menu("Bazaar Orders");
        wait(3);
        sacks(10, "Added items:\n  +500 Raw Cod (Fishing Sack)");
        loot(0);
        wait(20);
        reel();
        menu("Pets");
        sacks(10, "Added items:\n  +5 Raw Cod (Fishing Sack)");
        loot(50);
    }

    @Test
    void commonSackItemsNeedARecentCatch() {
        reel();
        wait(20);
        sacks(30, "Added items:\n  +50 Rotten Flesh (Combat Sack)\n  +1 Raw Cod (Fishing Sack)");
        loot(10);
        reel();
        sacks(5, "Added items:\n  +50 Rotten Flesh (Combat Sack)");
        loot(110);
    }

    @Test
    void aCompactingSackIsNoSecondCatch() {
        reel();
        sacks(20, "Added items:\n  +200 Raw Cod (Fishing Sack)\n  +1 Enchanted Raw Cod (Fishing Sack)",
                "Removed items:\n  -160 Raw Cod (Fishing Sack)");
        loot(2000);
        sacks(20, "Added items:\n  +3 Enchanted Raw Cod (Fishing Sack)", "Removed items:\n  -160 Raw Cod (Fishing Sack)");
        loot(2000 + 2 * 1600);
    }

    @Test
    void lootTakenOutOfASackIsNoCatch() {
        replay.prices().name("MAGMA_CORE", "Magma Core").bazaar("MAGMA_CORE", 1200, 1000);
        reel();
        wait(10);
        gained("MAGMA_CORE", 2);
        loot(2000);
        sacks(5, "Removed items:\n  -2 Magma Core (Combat Sack)");
        loot(0);
    }

    @Test
    void creatureDropsMayComeLateButCommonItemsNot() {
        replay.prices().bazaar("MAGMA_CORE", 1200, 1000);
        gained("MAGMA_CORE", 1);
        loot(0);
        reel();
        wait(20);
        gained("ROTTEN_FLESH", 5);
        gained("RAW_FISH", 5);
        gained("MAGMA_CORE", 1);
        loot(1000);
        wait(40);
        gained("MAGMA_CORE", 1);
        loot(1000);
    }

    @Test
    void shardsAndBooksHaveAPrice() {
        replay.prices().bazaar("SHARD_WATER_SNAKE", 420, 250).bazaar("SHARD_ABYSSAL_LANTERN", 40, 30)
                .bazaar("ENCHANTMENT_MAGNET_6", 900, 700);
        chat("\uE025 GOOD CATCH! You caught Water Snake Shard x3!");
        loot(750);
        chat("⛃ GOOD CATCH! You caught an Abyssal Lanternfish Shard!");
        loot(780);
        replay.kernel().events().post(new ItemGained("ENCHANTED_BOOK", "ENCHANTMENT_MAGNET_6", "Enchanted Book", 1));
        loot(1480);
    }

    @Test
    void blackHoleShardsCountOnlyWhileFishing() {
        // Feesh ShardsCaughtPublisher.kt has both lines.
        replay.prices().bazaar("SHARD_SEA_ARCHER", 420, 250).bazaar("SHARD_CARROT_KING", 400, 300);
        chat("You caught a Sea Archer Shard!");
        loot(0);
        gained("RAW_FISH", 5);
        loot(0);
        reel();
        wait(20);
        chat("You caught x4 Carrot King Shards!");
        loot(1200);
        chat("You caught a Sea Archer Shard!");
        loot(1450);
    }

    @Test
    void clayInTheSackIsTheBallNotTheBlock() {
        replay.prices().name("CLAY", "Clay").npc("CLAY", 900).name("CLAY_BALL", "Clay Ball").npc("CLAY_BALL", 3);
        reel();
        sacks(20, "Added items:\n  +4 Clay (Fishing Sack)");
        loot(12);
        sacks(20, "Added items:\n  +4 Clay Ball (Fishing Sack)");
        loot(24);
    }

    @Test
    void gearCountsAsSalvageOrNpcNeverAsAListing() {
        replay.prices().bazaar("ESSENCE_CRIMSON", 1200, 1100).npc("SLUG_BOOTS", 5000).averageBin("SLUG_BOOTS", 90000, 90000)
                .npc("TAURUS_HELMET", 50000).averageBin("TAURUS_HELMET", 300000, 300000);
        reel();
        gained("SLUG_BOOTS", 1);
        loot(15 * 1100);
        gained("TAURUS_HELMET", 1);
        loot(16500 + 50000);
        replay.prices().valuation(Valuation.NPC);
        gained("SLUG_BOOTS", 1);
        loot(66500 + 5000);
    }

    @Test
    void thePreviewCountsBaitAndGivesBackRefunds() {
        cast();
        preview("WHALE_BAIT", 900);
        gained("WHALE_BAIT", 64); // the preview itself appearing
        loot(0);
        costs(0);
        preview("WHALE_BAIT", 898);
        costs(200);
        preview("WHALE_BAIT", 899);
        costs(100);
        // The sack message tells the same.
        sacks(20, "Added items:\n  +1 Whale Bait (Bait Sack)", "Removed items:\n  -2 Whale Bait (Bait Sack)");
        costs(100);
        // The star returns while another tool is held.
        replay.kernel().events().post(new InventorySnapshot(Map.of(8, stack("SKYBLOCK_MENU", 1))));
        lost("WHALE_BAIT", 64);
        preview("WHALE_BAIT", 898);
        costs(200);
        assertTrue(card().contains("Bait used") && card().contains("2 \u00B7 200"), card());
        assertFalse(card().contains("Costs"), "bait stands in its own row");
    }

    @Test
    void theLastBaitsOfThePreviewCountOnce() {
        cast();
        preview("WHALE_BAIT", 20);
        preview("WHALE_BAIT", 19);
        lost("WHALE_BAIT", 1);
        costs(100);
    }

    @Test
    void movedBaitIsNotUsed() {
        cast();
        preview("WHALE_BAIT", 900);
        preview("WHALE_BAIT", 836);
        costs(0);
        menu("Bait Sack");
        preview("WHALE_BAIT", 834);
        costs(0);
        sacks(20, "Removed items:\n  -2 Whale Bait (Bait Sack)");
        costs(0);
        hook.clear();
        wait(30);
        preview("WHALE_BAIT", 833);
        lost("WHALE_BAIT", 1);
        costs(0);
    }

    @Test
    void baitFromTheInventory() {
        cast();
        lost("WHALE_BAIT", 1);
        costs(100);
        gained("WHALE_BAIT", 1);
        costs(0);
        loot(0);
        lost("WHALE_BAIT", 32);
        costs(0);
        replay.prices().valuation(Valuation.NPC);
        lost("WHALE_BAIT", 1);
        costs(44);
    }

    @Test
    void shurikensAndMobyDucks() {
        replay.prices().bazaar("FAKE_SHURIKEN", 75_000, 60_000).bazaar("MOBY_DUCK_COLLECTOR_EDITION", 6_000_000, 4_000_000);
        cast();
        lost("FAKE_SHURIKEN", 1);
        costs(0);
        replay.kernel().events().post(new ItemUsed(stack("FAKE_SHURIKEN", 1), new Vec3(0, 65, 0), new Vec3(0, 0, 1), 0));
        lost("FAKE_SHURIKEN", 1);
        costs(75_000);
        chat("You consumed a Moby-Duck: Collector's Edition and gained +30\u262F Fishing Wisdom for 60m!");
        costs(6_075_000);
        assertTrue(card().contains("Costs"));
        assertFalse(card().contains("Bait used"));
        lost("WHALE_BAIT", 1);
        costs(6_075_100);
        assertEquals(100L, values.get(FishingTracker.BAIT_COST).orElseThrow());
        assertTrue(card().contains("Costs") && card().contains("Bait used"));
    }

    @Test
    void anUnknownCostIsMarked() {
        cast();
        lost("ICE_BAIT", 2);
        costs(0);
        assertEquals(2L, values.get(FishingTracker.COSTS_UNPRICED).orElseThrow());
        assertTrue(card().contains("2 \u00B7 no price"), card());
        gained("ICE_BAIT", 2);
        assertEquals(0L, values.get(FishingTracker.COSTS_UNPRICED).orElseThrow());
        assertFalse(card().contains("Costs") || card().contains("Bait used"));
    }

    @Test
    void namesABaitOnlyOnceItClearlyLoses() {
        cast();
        for (int used = 0; used < 99; used++) lost("WHALE_BAIT", 1);
        assertTrue(values.get(FishingTracker.BAIT_LOSS).isEmpty());
        lost("WHALE_BAIT", 1);
        assertEquals("Whale Bait -10k", values.get(FishingTracker.BAIT_LOSS).orElseThrow());
        assertTrue(card().contains("Bait at a loss"));
        replay.prices().bazaar("MAGMA_CORE", 12_000, 10_001);
        gained("MAGMA_CORE", 1);
        assertTrue(values.get(FishingTracker.BAIT_LOSS).isEmpty());
        assertEquals(1L, values.get(FishingTracker.NET).orElseThrow());
    }

    @Test
    void savedTotalsStayAndAreasSubtractCosts() {
        chat("Profile ID: " + PROFILE);
        // As an earlier version saved it: coins, no costs.
        tracker().add("coins", 1000);
        tracker().add("item.Raw Cod", 1000);
        tracker().resetSession();
        replay.ticks(100);
        assertEquals(1000L, values.get(FishingTracker.LIFETIME).orElseThrow());
        assertEquals(1000L, values.get(FishingTracker.NET_TOTAL).orElseThrow());
        assertEquals(0L, values.get(FishingTracker.PROFIT).orElseThrow());
        chat("A Squid appeared.");
        reel();
        chat("You caught 500 Coins!");
        cast();
        lost("WHALE_BAIT", 1);
        assertEquals(1500L, values.get(FishingTracker.LIFETIME).orElseThrow());
        assertEquals(1400L, values.get(FishingTracker.NET_TOTAL).orElseThrow());
        assertEquals(400L, values.get(Id.of("fishing.area_coins")).orElseThrow());
    }

    @Test
    void aWarpNeitherLosesTheSackMessageNorCountsBait() {
        chat("Profile ID: " + PROFILE);
        reel();
        chat("GOOD CATCH! You caught 4x Raw Cod!");
        preview("WHALE_BAIT", 900);
        replay.warp("mini2", "hub", "Apple", PROFILE);
        wait(3);
        preview("WHALE_BAIT", 898);
        costs(0);
        sacks(20, "Added items:\n  +9 Raw Cod (Fishing Sack)");
        loot(90);
    }

    @Test
    void whatThePersonalCompactorMakesIsNoSecondCatch() {
        for (boolean productFirst : new boolean[] {false, true}) {
            reel();
            gained("RAW_FISH", 158);
            wait(5);
            reel();
            // The two fish of this catch complete the stack in the same tick.
            if (productFirst) gained("ENCHANTED_RAW_FISH", 1);
            lost("RAW_FISH", 158);
            if (!productFirst) gained("ENCHANTED_RAW_FISH", 1);
            replay.ticks(3);
            loot(productFirst ? 2 * 1580 : 1580);
            wait(5);
        }
        // One that the rod brought up still counts, also beside a compacted one.
        reel();
        gained("ENCHANTED_RAW_FISH", 1);
        replay.ticks(3);
        loot(3160 + 1600);
        wait(5);
        reel();
        lost("RAW_FISH", 160);
        gained("ENCHANTED_RAW_FISH", 2);
        replay.ticks(3);
        loot(4760 + 1600);
    }

    @Test
    void aCompactedStackThatGoesIntoASackCountsOnce() {
        reel();
        gained("RAW_FISH", 160);
        lost("RAW_FISH", 160);
        loot(1600);
        wait(10);
        sacks(20, "Added items:\n  +1 Enchanted Raw Cod (Fishing Sack)");
        loot(1600);
        reel();
        sacks(5, "Added items:\n  +1 Enchanted Raw Cod (Fishing Sack)");
        loot(3200);
    }

    @Test
    void aSackCompactsByTheRecipe() {
        replay.prices().name("MAGMA_FISH", "Magmafish").name("MAGMA_FISH_SILVER", "Silver Magmafish")
                .npc("MAGMA_FISH_SILVER", 1600);
        reel();
        sacks(20, "Added items:\n  +90 Magmafish (Lava Fishing Sack)\n  +1 Silver Magmafish (Lava Fishing Sack)",
                "Removed items:\n  -80 Magmafish (Lava Fishing Sack)");
        loot(90 * 40);
    }

    @Test
    void whatComesBackFromTheStashIsNoCatch() {
        replay.prices().name("MAGMA_CORE", "Magma Core").bazaar("MAGMA_CORE", 1200, 1000);
        reel();
        wait(10);
        gained("MAGMA_CORE", 1);
        loot(1000);
        wait(5);
        // The line can come after the items or before them.
        gained("MAGMA_CORE", 3);
        chat("From stash: Magma Core");
        loot(1000);
        gained("MAGMA_CORE", 2);
        loot(1000);
        chat("From stash: Raw Cod");
        reel();
        sacks(20, "Added items:\n  +500 Raw Cod (Fishing Sack)");
        loot(1000);
        wait(5);
        gained("MAGMA_CORE", 1);
        loot(2000);
    }

    @Test
    void anAreaGivesBackWhatCameFromTheStash() {
        replay.prices().bazaar("MAGMA_CORE", 1200, 1000).name("MAGMA_CORE", "Magma Core");
        chat("Profile ID: " + PROFILE);
        chat("A Squid appeared.");
        reel();
        chat("You caught 500 Coins!");
        gained("MAGMA_CORE", 3);
        chat("From stash: Magma Core");
        loot(500);
        assertEquals(500L, values.get(Id.of("fishing.area_coins")).orElseThrow());
    }

    @Test
    void costsSwitchedOffAreNowhere() {
        cast();
        for (int used = 0; used < 100; used++) lost("WHALE_BAIT", 1);
        chat("A Squid appeared.");
        costs(10_000);
        replay.kernel().settings().set(FishingTracker.BAIT_COSTS, false);
        for (var key : List.of(FishingTracker.COSTS, FishingTracker.BAIT_COST, FishingTracker.BAIT_USED,
                FishingTracker.BAIT_LOSS)) assertTrue(values.get(key).isEmpty(), key.toString());
        assertEquals(0L, values.get(FishingTracker.NET).orElseThrow());
        assertFalse(card().contains("Costs") || card().contains("Bait"));
        replay.kernel().settings().set(FishingTracker.BAIT_COSTS, true);
        costs(10_000);
    }

    @Test
    void aCostIsTakenOffAnAreaOnce() {
        chat("Profile ID: " + PROFILE);
        chat("A Squid appeared.");
        reel();
        chat("You caught 500 Coins!");
        cast();
        lost("WHALE_BAIT", 1);
        assertEquals(400L, values.get(Id.of("fishing.area_coins")).orElseThrow());
        gained("WHALE_BAIT", 1);
        assertEquals(500L, values.get(Id.of("fishing.area_coins")).orElseThrow());
    }

    @Test
    void baitThatALineNamesIsACatch() {
        reel();
        gained("WHALE_BAIT", 3);
        loot(0);
        chat("GOOD CATCH! You caught 3x Whale Bait!");
        loot(240);
        wait(5);
        reel();
        chat("GOOD CATCH! You caught 2x Whale Bait!");
        gained("WHALE_BAIT", 5);
        loot(400);
    }

    @Test
    void aRareDropCountsOnceWhenItArrivesLate() {
        replay.prices().bazaar("MAGMA_CORE", 1200, 1000);
        reel();
        chat("RARE DROP! Magma Core");
        loot(1000);
        wait(10);
        gained("MAGMA_CORE", 1);
        loot(1000);
        gained("MAGMA_CORE", 1);
        loot(2000);
        chat("RARE DROP! Magma Core"); // no reel and no creature: somebody else's work
        loot(2000);
    }

    @Test
    void aPetCountsInTheRarityItCame() {
        replay.prices().averageBin("SQUID;0", 100, 100).averageBin("SQUID;4", 900, 900);
        reel();
        chat("\uE025 GREAT CATCH! You caught a [Lvl 1] Squid!");
        gained("SQUID;4", 1);
        loot(900);
    }

    @Test
    void aFrogCountsAsItsLotus() {
        replay.prices().bazaar("LOTUS", 12, 10);
        reel();
        gained("REALITY_HOPPER_SILVER", 1);
        loot(400);
    }
}
