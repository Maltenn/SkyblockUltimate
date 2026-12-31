package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.features.garden.PestProfit.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.PurseChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.price.ValuationPolicy;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PestProfitTest {
    private static final String LOOT = PestLootPatterns.LOOT.examples().getFirst();
    private static final String RARE = PestLootPatterns.RARE.examples().getFirst();
    private static final String SPRAY = "SPRAYONATOR! You sprayed Plot - 7 with 3 Plant Matter!";
    private static final String PROFILE = "Profile ID: 12345678-1234-1234-1234-123456789ab";
    private final List<Map<String, Object>> kills = new ArrayList<>();
    private final List<Map<String, Object>> drops = new ArrayList<>();
    private final List<Map<String, Object>> valuable = new ArrayList<>();
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Tracker tracker;
    private Settings settings;
    private Values values;

    @TempDir Path folder;

    @BeforeEach void start() {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> now, new ModuleDescriptor(module.id(), module.dependsOn(),
                module.features().stream().filter(f -> f.id().equals(Id.of("garden.pest_profit"))).toList()));
        settings = game.kernel().settings();
        settings.set(ALERT_VALUE, 1_000_000L);
        values = game.session().values();
        tracker = game.kernel().services().get(Trackers.class).tracker(Id.of("garden_pest_profit"));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "garden", null));
        chat(PROFILE + "1");
        game.prices().bazaar("ENCHANTED_POTATO", 700, 640).name("ENCHANTED_POTATO", "Enchanted Potato")
                .bazaar("WART", 160000, 150000).name("WART", "Mutant Nether Wart")
                .bazaar("PLANT_MATTER", 2000, 1000);
        game.services().triggers().listen(Id.of("garden.pest_kill"), kills::add);
        game.services().triggers().listen(Id.of("garden.pest_drop"), drops::add);
        game.services().triggers().listen(Id.of("garden.pest_valuable_drop"), valuable::add);
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }
    private void purse(long amount) { game.kernel().events().post(new PurseChanged(0, amount)); }
    private void bits(String amount) {
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/14/26 m1A"),
                GameText.of(" Late Winter 14th"), GameText.of("Purse: 1,000"), GameText.of("Bits: " + amount))));
    }

    @Test void loot() {
        chat(LOOT);
        assertEquals(4480L, values.get(PROFIT_SESSION).orElseThrow());
        assertEquals(1L, values.get(KILLS_SESSION).orElseThrow());
        assertEquals("Locust +4.5k", values.get(LAST_KILL).orElseThrow());
        assertEquals(Map.of("pest", "locust", "value", 4480L), kills.getFirst());
        assertTrue(values.get(PROFIT_BY_PEST).orElseThrow().startsWith("Locust +4.5k (1)"));
        assertEquals("Enchanted Potato", tracker.label("name_ENCHANTED_POTATO").orElseThrow());
    }

    @Test void fieldMouse() {
        for (int i = 1; i <= 6; i++) {
            game.prices().name("ID" + i, "Item " + i).npc("ID" + i, i);
            chat("You received 1x Item " + i + " for killing a Field Mouse!");
        }
        assertEquals(1, kills.size());
        assertEquals(21, tracker.session("profit_field_mouse"));
    }

    @Test void rareAndAlert() {
        chat(LOOT);
        chat(RARE);
        assertEquals(1354480, tracker.session("profit_locust"));
        assertEquals(true, drops.getLast().get("rare"));
        assertEquals(1, valuable.size());
        game.ticks(1);
        assertEquals(List.of("sound RARE", "title Mutant Nether Wart ×9 1.4M"), game.alerts());
        settings.set(ALERT_VALUE, 2_000_000L);
        chat(RARE);
        game.ticks(1);
        assertEquals(2, game.alerts().size());
    }

    @Test void beforeKillUsesOriginalPriceAndOrphanExpires() {
        chat(RARE);
        game.prices().bazaar("WART", 100, 100);
        now = now.plusMillis(500);
        chat(LOOT);
        assertEquals(1354480, tracker.session("profit_locust"));
        now = now.plusSeconds(4);
        chat(RARE);
        now = now.plusSeconds(4);
        game.ticks(20);
        assertEquals(900, tracker.session("profit_unknown"));
        assertEquals("unknown", drops.getLast().get("pest"));
    }

    @Test void petCorrectedOnlyOnce() {
        game.prices().lowestBin("SLUG;3", 1e6).lowestBin("SLUG;4", 5e6);
        chat(LOOT);
        chat("PET DROP! Slug (+78)");
        assertEquals("Slug ~1M", values.get(LAST_DROP).orElseThrow());
        for (String key : List.of("SLUG;4", "SLUG;3")) {
            game.kernel().events().post(new ItemGained("PET", key, "Slug", 1));
        }
        assertEquals("Slug 5M", values.get(TOP_DROP).orElseThrow());
        assertEquals(5004480, tracker.session("profit_locust"));
        assertEquals(1, tracker.session("item_SLUG"));
        assertEquals(1, valuable.size());
    }

    @Test void oneAbsurdListingIsNoIncome() {
        game.prices().lowestBin("SLUG;3", 300e6).averageBin("SLUG;3", 1e6, 1e6).lowestBin("SLUG;4", 400e6).averageBin("SLUG;4", 5e6, 5e6);
        chat(LOOT);
        chat("PET DROP! Slug (+78)");
        assertEquals("Slug ~1M", values.get(LAST_DROP).orElseThrow());
        game.kernel().events().post(new ItemGained("PET", "SLUG;4", "Slug", 1));
        assertEquals(5004480, tracker.session("profit_locust"));
    }

    @Test void silentBook() {
        String key = "ENCHANTMENT_PESTERMINATOR_1";
        game.prices().lowestBin(key, 3100000).name(key, "Pesterminator I");
        var book = new ItemGained("ENCHANTED_BOOK", key, "Enchanted Book", 1);
        game.kernel().events().post(book);
        chat(LOOT);
        game.kernel().events().post(book);
        now = now.plusSeconds(10);
        game.kernel().events().post(book);
        assertEquals(3104480, tracker.session("profit_locust"));
        assertEquals("Pesterminator I 3.1M", values.get(TOP_DROP).orElseThrow());
    }

    @Test void purseRisesAfterAKillNeverChangeProfit() {
        tracker.count("active_seconds", 1);
        now = now.plusSeconds(30);
        chat(LOOT);
        for (long rise : List.of(1L, 1_000L, 4_000L, 10_000L)) {
            purse(rise);
            assertEquals(4480L, values.get(PROFIT_SESSION).orElseThrow());
            assertEquals(537600L, values.get(PROFIT_PER_HOUR).orElseThrow());
            assertEquals(4480L, values.get(PROFIT_PER_KILL).orElseThrow());
            assertEquals("Locust +4.5k (1) 4.5k/kill", values.get(PROFIT_BY_PEST).orElseThrow());
            assertEquals(4480, tracker.session("profit_locust"));
            assertEquals(4480L, values.get(PROFIT_TOTAL).orElseThrow());
        }
    }

    private void restart() {
        game.services().trackers().flush();
        healthy();
        start();
    }

    @Test void savedPurseGainsAreExcludedOnceOnlyFromTheCombinedTotal() {
        tracker.count("profit", 8480);
        tracker.count("profit_locust", 8480);
        tracker.count("coins", 4000);
        restart();
        assertEquals(4480L, values.get(PROFIT_TOTAL).orElseThrow());
        game.warp("mini2", "garden", "Apple", "12345678-1234-1234-1234-123456789ab1");
        assertEquals(4480L, values.get(PROFIT_TOTAL).orElseThrow());
        settings.set(PEST, "locust");
        assertEquals(8480L, values.get(PROFIT_TOTAL).orElseThrow());
        settings.set(PEST, PestDrops.ALL);
        chat(PROFILE + "2");
        chat(LOOT);
        assertEquals(4480L, values.get(PROFIT_TOTAL).orElseThrow());
        chat(PROFILE + "1");
        chat(LOOT);
        assertEquals(8960L, values.get(PROFIT_TOTAL).orElseThrow());
        restart();
        assertEquals(8960L, values.get(PROFIT_TOTAL).orElseThrow());
        assertEquals(12960, tracker.total("profit"));
        assertEquals(4000, tracker.total("coins"));
        chat(PROFILE + "2");
        assertEquals(4480L, values.get(PROFIT_TOTAL).orElseThrow());
    }

    @Test void measuredBits() {
        bits("1,000");
        chat(LOOT);
        bits("1,010");
        assertEquals(10L, values.get(BITS_SESSION).orElseThrow());
        assertEquals(4480, tracker.session("profit"));
        settings.set(BITS_VALUE, 700.0);
        bits("1,020");
        assertEquals(11480, tracker.session("profit"));
    }

    @Test void sprays() {
        chat(SPRAY);
        assertEquals(6000L, values.get(SPRAY_COST).orElseThrow());
        assertEquals(-6000, tracker.session("profit"));
        settings.set(SPRAYS, false);
        chat(SPRAY);
        assertEquals(-6000, tracker.session("profit"));
        assertEquals("CHEESE_FUEL", SprayTable.idForMaterial("tasty cheese").orElseThrow());
    }

    @Test void filterOnlyChangesDisplay() {
        var filter = game.services().chatFilter();
        assertEquals(Decision.replace("+7x Enchanted Potato · Locust · 4.5k"), filter.decide(LOOT));
        settings.set(CHAT, "keep");
        assertEquals(Decision.KEEP, filter.decide(LOOT));
        settings.set(CHAT, "hide");
        assertEquals(Decision.HIDE, filter.decide(LOOT));
        assertEquals(Decision.KEEP, filter.decide(RARE));
        assertEquals(Decision.KEEP, filter.decide("hello"));
        chat(LOOT);
        assertEquals(4480, tracker.session("profit"));
    }

    @Test void farmingBetweenKills() {
        var crop = values.publish(FarmingRate.CROP);
        crop.set("Potato");
        chat(LOOT);
        for (int i = 0; i < 300; i++) {
            now = now.plusSeconds(1);
            game.ticks(20);
        }
        chat(LOOT);
        assertEquals(300, tracker.session("active_seconds"));
        assertEquals(107520L, values.get(PROFIT_PER_HOUR).orElseThrow());
    }

    @Test void unpriced() {
        chat("You received 1x New Item for killing a Gnome!");
        assertEquals(1, tracker.session("item_NEW_ITEM"));
        assertTrue(values.get(PROFIT_UNPRICED).orElseThrow());
        assertTrue(content(values).toString().contains("~+0"));
    }

    @Test void resetAndProfile() {
        chat(LOOT);
        game.services().triggers().fire(Id.of("garden.pest_profit_reset"), Map.of());
        assertEquals(0L, values.get(PROFIT_SESSION).orElseThrow());
        assertTrue(values.get(PROFIT_PER_KILL).isEmpty());
        assertEquals(4480L, values.get(PROFIT_TOTAL).orElseThrow());
        chat(PROFILE + "2");
        assertEquals(0L, values.get(PROFIT_TOTAL).orElseThrow());
    }

    @Test void sharedPriceAndNonBazaarFallback() {
        settings.set(FarmingRate.PRICE_SOURCE, "sell_order");
        chat(LOOT);
        assertEquals(4900, tracker.session("profit"));
        game.prices().name("VINYL", "DynaMITES Vinyl").npc("VINYL", 1).lowestBin("VINYL", 20000);
        chat("RARE DROP! DynaMITES Vinyl (+130)");
        assertEquals(24900, tracker.session("profit"));
    }

    private void valuation(Valuation next) {
        game.prices().npc("ENCHANTED_POTATO", 480).valuation(next);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.VALUATION));
    }

    @Test void aSwitchValuesOnlyWhatComesAfterIt() {
        chat(LOOT);
        assertEquals(4480, tracker.session("profit"));
        valuation(Valuation.NPC);
        assertEquals(4480, tracker.session("profit"));
        chat(LOOT);
        assertEquals(4480 + 3360, tracker.session("profit"));
        assertEquals(Decision.replace("+7x Enchanted Potato · Locust · 3.4k"),
                game.services().chatFilter().decide(LOOT));
        settings.set(FarmingRate.PRICE_SOURCE, "insta_sell");
        chat(LOOT);
        assertEquals(4480 + 3360 + 4480, tracker.session("profit"));
    }

    @Test void aSavedSourceStaysAChoiceOnIronman() {
        game.kernel().settings().loadJson("{\"_version\":1,\"garden.farming.price_source\":\"sell_order\"}");
        valuation(Valuation.NPC);
        game.prices().lowestBin("SLUG;3", 1e6);
        chat(LOOT);
        chat("PET DROP! Slug (+78)");
        assertEquals(1_004_900, tracker.session("profit"));
    }

    @Test void withoutAnNpcPriceADropIsUnknownNotZero() {
        String key = "ENCHANTMENT_PESTERMINATOR_1";
        game.prices().lowestBin("SLUG;3", 1e6).lowestBin(key, 3e6).name(key, "Pesterminator I")
                .name("VINYL", "DynaMITES Vinyl").lowestBin("VINYL", 20000);
        valuation(Valuation.NPC);
        chat("You received 1x DynaMITES Vinyl for killing a Mite!");
        assertEquals("Mite", values.get(LAST_KILL).orElseThrow());
        assertEquals("DynaMITES Vinyl", values.get(LAST_DROP).orElseThrow());
        assertEquals("Mite (1)", values.get(PROFIT_BY_PEST).orElseThrow());
        String card = content(values).toString();
        assertTrue(card.contains("1 kill") && !card.contains("+0") && !card.contains("Profit per kill"), card);
        assertEquals(Decision.replace("+1x DynaMITES Vinyl · Mite"),
                game.services().chatFilter().decide("You received 1x DynaMITES Vinyl for killing a Mite!"));
        chat("PET DROP! Slug (+78)");
        game.kernel().events().post(new ItemGained("PET", "SLUG;3", "Slug", 1));
        game.kernel().events().post(new ItemGained("ENCHANTED_BOOK", key, "Enchanted Book", 1));
        assertEquals(0, tracker.session("profit"));
        assertEquals(3, tracker.session("unpriced"));
        assertTrue(values.get(TOP_DROP).isEmpty());
        assertTrue(game.alerts().isEmpty());
        chat(LOOT);
        card = content(values).toString();
        assertTrue(card.contains("~+3.4k") && card.contains("Profit per kill") && !card.contains("+0"), card);
        // Trading again: the pet was booked without a price and stays so.
        valuation(Valuation.MARKET);
        game.kernel().events().post(new ItemGained("PET", "SLUG;3", "Slug", 1));
        assertEquals(3360, tracker.session("profit"));
    }

    @Test void theRealPreferenceSurvivesAWarpWithALateProfile() {
        String id = "12345678-1234-1234-1234-123456789ab1";
        var policy = new ValuationPolicy();
        policy.update("auto", Optional.of(id), Optional.of("Ironman"), true);
        valuation(policy.current());
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "garden", null));
        policy.update("auto", Optional.empty(), Optional.empty(), false);
        valuation(policy.current());
        chat(LOOT);
        chat("Profile ID: " + id);
        policy.update("auto", Optional.of(id), Optional.empty(), false);
        valuation(policy.current());
        chat(LOOT);
        policy.update("auto", Optional.of(id), Optional.of("Ironman"), true);
        valuation(policy.current());
        assertTrue(tracker.total("kills") > 0);
        assertEquals(3360 * tracker.total("kills"), tracker.total("profit"), "only NPC prices in an Ironman total");
    }

    @Test void aSprayCostsNothingWhereOnlyNpcPricesCount() {
        valuation(Valuation.NPC);
        chat(SPRAY);
        assertEquals(3, tracker.session("spray_count"));
        assertEquals(0, tracker.session("sprays"));
        assertEquals(0, tracker.session("unpriced"));
        valuation(Valuation.MARKET);
        chat(SPRAY);
        assertEquals(-6000, tracker.session("sprays"));
    }

    @Test void aDropStillWaitingFollowsAProfileReadLate() {
        chat(RARE);
        valuation(Valuation.NPC);
        chat(LOOT);
        assertEquals(3360, tracker.session("profit"));
        assertEquals(1, tracker.session("unpriced"));
    }

    @Test void activityAndUnpricedSpray() {
        var alive = values.publish(Pests.ALIVE);
        alive.set(1L);
        game.ticks(20);
        assertEquals(1, tracker.session("active_seconds"));
        chat("SPRAYONATOR! You sprayed Plot - 6 with Compost!");
        assertEquals(1, tracker.session("spray_count"));
        assertTrue(values.get(PROFIT_UNPRICED).orElseThrow());
    }

    @Test void leavingGardenSettlesPendingAndKeepsSessionBest() {
        chat(RARE);
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "hub", null));
        assertEquals(1350000, tracker.session("profit_unknown"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "garden", null));
        chat(LOOT);
        assertEquals("Mutant Nether Wart ×9 1.4M", values.get(TOP_DROP).orElseThrow());
    }

    @Test void card() {
        assertEquals(Element.EMPTY, content(values));
        for (String pest : List.of("Locust", "Slug", "Mite", "Fly")) chat(LOOT.replace("Locust", pest));
        String card = content(values).toString();
        for (String text : List.of("Fly", "Locust", "Mite", "Pest profit", "Profit per kill")) assertTrue(card.contains(text));
        assertFalse(card.contains("Profit/h"), "no rate before it is measured");
        assertFalse(card.contains("Slug"));
        assertFalse(card.contains("Spray cost"));
        chat(SPRAY);
        assertTrue(content(values).toString().contains("Spray cost"));
        assertFalse(content(values).toString().contains("Mite"));
    }

    private void hold(ValuePublisher<SkyblockItem> hand, String id) {
        hand.set(new SkyblockItem(id, Optional.empty(), id, List.of(), 1,
                Optional.empty(), "", false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(),
                Optional.empty(), Map.of()));
    }

    @Test void feastIngredientsAndShardsOfPests() {
        game.prices().bazaar("DEEPFRIES", 5000, 4000).name("DEEPFRIES", "Deepfries").bazaar("SHARD_MITE", 90000, 80000);
        var hand = values.publish(SkyblockValues.HELD_ITEM);
        hold(hand, "THEORETICAL_HOE_WHEAT_3");
        chat("RARE CROP! Deepfries (+97)");
        assertEquals(0, tracker.session("profit"), "farmed, not from a pest");
        hold(hand, "SKYMART_VACUUM");
        chat("RARE CROP! Deepfries (+97)");
        chat("RARE CROP! Cropie (+97)");
        assertEquals(4000, tracker.session("profit_locust"));
        chat("CHARM! You charmed the Mite and received 2 Mite Shards!");
        chat("CHARM! You charmed the Haggard and received 1 Haggard Shard!");
        chat("LASSO! You caught x1 Mite Shards!");
        assertEquals(240000, tracker.session("profit_mite"));
        assertEquals(244000, tracker.session("profit"));
        // Shards whose name is not the pest's, or whose product id is not their name.
        game.prices().bazaar("SHARD_KEELED_SLUG", 1200, 1000).bazaar("SHARD_CROPEETLE", 2500, 2000);
        chat("CHARM! You charmed the Slug and received 1 Keeled Slug Shard!");
        chat("You caught a Beetle Shard!");
        assertEquals(1000, tracker.session("profit_slug"));
        assertEquals(2000, tracker.session("profit_beetle"));
        settings.set(SKIP, "Beetle Shard");
        assertEquals(245000L, values.get(PROFIT_SESSION).orElseThrow());
        settings.set(SKIP, "");
    }

    @Test void onePestAndDropsLeftOut() {
        chat(LOOT);
        chat(RARE);
        chat(LOOT.replace("Locust", "Fly"));
        settings.set(SKIP, "mutant nether wart, Nothing");
        assertEquals(8960L, values.get(PROFIT_SESSION).orElseThrow());
        assertEquals(8960L, values.get(PROFIT_TOTAL).orElseThrow());
        assertEquals("Fly +4.5k (1) 4.5k/kill · Locust +4.5k (1) 4.5k/kill", values.get(PROFIT_BY_PEST).orElseThrow());
        settings.set(SKIP, "");
        settings.set(PEST, "locust");
        assertEquals(1354480L, values.get(PROFIT_SESSION).orElseThrow());
        assertEquals(1L, values.get(KILLS_SESSION).orElseThrow());
        assertFalse(content(values).toString().contains("Fly"));
        assertFalse(content(values).toString().contains("Drops"));
        values.publish(HudWidget.EXPANDED).set(true);
        String card = content(values).toString();
        assertTrue(card.contains("Mutant Nether Wart ×9") && card.contains("Enchanted Potato ×7"), card);
    }
}
