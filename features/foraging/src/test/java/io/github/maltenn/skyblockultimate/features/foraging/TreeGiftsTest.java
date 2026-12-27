package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.TreeGiftPatterns;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static io.github.maltenn.skyblockultimate.features.foraging.TreeGifts.*;
import static org.junit.jupiter.api.Assertions.*;

class TreeGiftsTest {
    private static final String A = "00000000-0000-0000-0000-000000000001";
    private static final String B = "00000000-0000-0000-0000-000000000002";
    private static final String EDGE = "▬".repeat(64);
    private static final String REWARD = "  +5 rewards gained! (hover)";
    private final List<Map<String, Object>> events = new ArrayList<>();
    private ReplayHarness game;
    private Values values;
    private Tracker tracker;
    private Instant now = Instant.EPOCH;

    @BeforeEach void start(@TempDir Path dir) {
        var modules = new GeneratedModule().modules().stream().map(m -> new ModuleDescriptor(m.id(),
                m.dependsOn(), m.features().stream().filter(f -> Set.of("foraging.tree_progress",
                "foraging.tree_gifts", "foraging.wood_rate", "foraging.contest").contains(f.id().value())).toList()));
        game = ReplayHarness.withServices(dir, () -> now, modules.toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        game.services().triggers().listen(Id.of("foraging.tree_gift"), events::add);
        game.warp("mini1", "foraging_2", "Apple", A);
        tracker = game.kernel().services().get(Trackers.class).tracker(Id.of("foraging.tree_gifts"));
    }

    @AfterEach void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private Decision line(String text, String... hover) {
        var decision = game.services().chatFilter().decide(text, List.of(hover));
        decision.onHoverCompact().ifPresent(Runnable::run);
        game.accept(new Facts.Chat(GameText.of(text), false, List.of(hover)));
        return decision;
    }

    private void open(String type, String percent) {
        assertTrue(line(EDGE).keeps());
        assertTrue(line("    TREE GIFT").keeps());
        line("  You helped cut " + percent + "% of the " + type + " Tree.");
    }

    @Test void aChameleonIsWorthItsShard() {
        game.prices().bazaar("SHARD_CHAMELEON", 60_000, 50_000);
        open("Fig", "15.2");
        line(REWARD, "Forest Whispers x40");
        line("BONUS GIFT");
        line("Chameleon (0.08%)");
        line(EDGE);
        assertEquals(50_000L, events.getFirst().get("value"));
        assertTrue(values.get(UNPRICED).isEmpty());
    }

    @Test void fixedLootShareAndAllBonuses() {
        game.prices().bazaar("ESSENCE_FOREST", 6, 5).bazaar("ENCHANTMENT_ULTIMATE_FIRST_IMPRESSION_1", 20, 10);
        open("Fig", "15.2");
        line(REWARD, "Forest Essence x4\nForest Whispers x40\nForaging Experience x1,000\nHOTF Experience x10",
                "Signal Enhancer (0.4%)", "Enchanted Book (First Impression I) x1", "Fig Log x5");
        line("");
        line("BONUS GIFT (2)");
        line("Enchanted Book (First Impression I) (0.4%)");
        line("Chameleon (0.08%) (2)");
        line("BONUS GIFT");
        line("Enchanted Book (Missile IV) (0.1% - 0.4%)");
        for (String phantom : TreeGiftPatterns.PHANTOM.examples()) line(phantom);
        var result = line(EDGE);
        assertTrue(result.block().size() > 8);
        assertEquals("Fig Tree · 15.2% · 5 rewards · Bonus: First Impression I, Chameleon, Missile IV",
                result.replacement().orElseThrow());
        assertEquals(30L, events.getFirst().get("value"));
        assertEquals(1, tracker.session("item:Chameleon"));
        assertEquals(0, tracker.session("item:Signal Enhancer"));
        assertEquals(0, tracker.session("item:Fig Log"));
        assertEquals(1000, tracker.session("foraging_xp"));
        assertEquals(0L, values.get(WoodRate.XP_SESSION).orElseThrow());
        assertEquals(40L, values.get(WHISPERS).orElseThrow());
        assertEquals(10L, values.get(HOTF).orElseThrow());
        assertEquals("Chameleon, Missile IV", values.get(UNPRICED).orElseThrow());
        assertTrue(game.said().isEmpty(), game.said().toString());
        now = now.plusSeconds(30);
        open("Mangrove", "100");
        line(REWARD, "Forest Essence x12", "Forest Whispers x100");
        line(EDGE);
        assertEquals(140L, values.get(WHISPERS).orElseThrow());
        assertEquals(16_800L, values.get(WHISPERS_HOUR).orElseThrow());
        assertEquals(2L, values.get(SESSION).orElseThrow());
        assertEquals(1.152, values.get(WHOLE).orElseThrow(), .00001);
        assertEquals(57.6, values.get(AVERAGE).orElseThrow());
        assertTrue(values.get(BONUS).isEmpty());
        assertEquals(10800L, values.get(COINS).orElseThrow());
        game.kernel().settings().set(WoodRate.PRICE_SOURCE, "sell_order");
        assertEquals(13920L, values.get(COINS).orElseThrow());
        assertEquals(15.2, tracker.session("share:fig"));
        assertEquals(100, tracker.session("share:mangrove"));
    }

    @Test void rangesNeedEvidenceAndNeverUseTheMaximumAsAnEstimate() {
        open("Fig", "100");
        line(REWARD, "Tender Wood x0-2", "Vinesap x0-3");
        game.kernel().events().post(new ItemGained("TENDER_WOOD", "TENDER_WOOD", "Tender Wood", 1));
        line(EDGE);
        assertEquals(1, tracker.session("item:Tender Wood"));
        assertEquals(0, tracker.session("item:Vinesap"));
        line("[Sacks] +2 items. (Last 20s.)", "+2 Vinesap (Foraging Sack)");
        assertEquals(2, tracker.session("item:Vinesap"));
        now = now.plusSeconds(31);
        open("Mangrove", "100");
        line(REWARD, "Tender Wood x0-2", "Vinesap x0-3");
        line(EDGE);
        assertEquals(1, tracker.session("item:Tender Wood"));
        assertEquals(2, tracker.session("item:Vinesap"));
        assertEquals(2, events.size());
    }

    @Test void detailsOnlyAndNoStaleRewardsAfterReset() {
        game.kernel().settings().set(WoodRate.GUARD_SECONDS, 0L);
        game.kernel().settings().set(WoodRate.AXE_ONLY, false);
        game.kernel().settings().set(TreeProgress.AXE_ONLY, false);
        game.kernel().events().post(new InventorySnapshot(Map.of()));
        game.kernel().events().post(new InventorySnapshot(Map.of(0, WoodsTest.stack("FIG_LOG", 4))));
        game.prices().bazaar("ESSENCE_FOREST", 6, 5);
        open("Fig", "15.2");
        line(REWARD, "Forest Essence x4");
        line("BONUS GIFT");
        line("◆ Fading White Rune I (0.05%)");
        line(EDGE);
        String tree = TreeProgress.render(values).toString();
        assertTrue(tree.contains("Fading White Rune I") && tree.contains("Cut 20% for 50% more"), tree);
        now = now.plusSeconds(30);
        open("Fig", "100");
        line("+0 rewards gained!");
        line(EDGE);
        assertFalse(WoodCard.render(values).toString().contains("Tree gifts"));
        try (var expanded = values.publish(HudWidget.EXPANDED)) {
            expanded.set(true);
            String wood = WoodCard.render(values).toString();
            assertTrue(wood.contains("Tree gifts") && wood.contains("No price: Fading White Rune I"), wood);
            assertTrue(wood.contains("Fig · 2 gifts · 1.15 trees · 57.6% avg"), wood);
            tracker.resetSession();
            game.ticks(10);
            assertFalse(WoodCard.render(values).toString().contains("Tree gifts"));
        }
    }

    @Test void lateInventoryAndNewBorder() {
        open("Fig", "100");
        line(REWARD, "Tender Wood x0-2", "Foraging Experience x1.5k");
        line(EDGE);
        game.kernel().events().post(new ItemGained("TENDER_WOOD", "TENDER_WOOD", "Tender Wood", 1));
        line("[Sacks] +1 item. (Last 20s.)", "+1 Tender Wood (Foraging Sack)");
        open("Fig", "100");
        line(REWARD, "Tender Wood x0-2");
        line(EDGE);
        assertEquals(1, tracker.session("item:Tender Wood"));
        assertEquals(1500, tracker.session("foraging_xp"));
        open("Mangrove", "100");
        open("Helix", "100");
        line("+0 rewards gained!");
        line(EDGE);
        assertEquals(4, events.size());
    }

    @Test void interruptedAndOversizeBlocksAreVisible() {
        line(EDGE);
        line("Party > Bob: TREE GIFT");
        line("You helped cut 100% of the Fig Tree.");
        assertTrue(line(EDGE).keeps());
        assertTrue(events.isEmpty());
        open("Moon Oak", "33");
        line("Party > Bob: hey");
        line("+0 rewards gained!");
        assertTrue(line(EDGE).keeps());
        assertEquals("moon_oak", events.getFirst().get("type"));
        assertEquals(0, tracker.session("gifts:fig"));
        open("Fig", "100");
        line(REWARD);
        for (int i = 0; i < 25; i++) line("");
        assertTrue(line(EDGE).keeps());
        assertEquals(2, events.size());
    }

    @Test void timeoutWarpAndProfileSwitch() {
        open("Fig", "100");
        line(REWARD, "Forest Essence x4");
        now = now.plusSeconds(6);
        game.ticks(20);
        assertTrue(line(EDGE).keeps());
        assertEquals(1, events.size());
        open("Mangrove", "100");
        line(REWARD, "Forest Essence x12");
        game.warp("mini2", "foraging_3", "Apple", A);
        assertEquals(2, events.size());
        assertEquals(16, tracker.session("item:Forest Essence"));
        open("Helix", "20");
        line(REWARD, "Desert Whispers x75");
        line("BONUS GIFT");
        line("Enchanted Book (Karma I) (0.02%)");
        line(EDGE);
        assertEquals(75L, values.get(WHISPERS).orElseThrow());
        assertEquals(3L, values.get(SESSION).orElseThrow());
        tracker.setLabel("last_bonus", "damaged");
        game.warp("mini3", "foraging_2", "Pear", B);
        assertEquals(0L, values.get(SESSION).orElseThrow());
        assertTrue(values.get(BONUS).isEmpty());
        assertEquals(3, events.size());
    }

    @Test void switchAndBaseChances() {
        game.kernel().settings().set(COMPACT, false);
        for (String tree : List.of("Mangrove", "Fig")) {
            open(tree, "100");
            line(REWARD);
            line("BONUS GIFT");
            line("Sweep Booster (1%)");
            assertTrue(line(EDGE).keeps());
        }
        assertEquals(1, game.said().size(), game.said().toString());
        assertTrue(game.said().getFirst().contains("Sweep Booster"));
        assertEquals(2, events.size());
    }

    @Test void allObservedBonusExamplesAndSteps() {
        for (String example : TreeGiftPatterns.DROP.examples()) {
            open("Fig", "100");
            line(REWARD);
            line("BONUS GIFT");
            line(example);
            assertTrue(line(EDGE).replacement().orElseThrow().contains("Bonus: "));
        }
        assertEquals(8, events.size());
        assertEquals("Cut 10% for a gift", hint(9));
        assertEquals("Cut 20% for 50% more", hint(10));
        assertEquals("Cut 33% for twice as much", hint(20));
        assertEquals("", hint(33));
    }

    @Test void giftsFollowTheWoodPriceAndTheProfile() {
        game.prices().bazaar("ESSENCE_FOREST", 6, 5).name("AMBER", "Amber").npc("AMBER", 2).bazaar("AMBER", 40, 30)
                .valuation(Valuation.NPC);
        open("Fig", "100");
        line(REWARD, "Forest Essence x4", "Amber x3");
        line(EDGE);
        assertEquals(6L, events.getFirst().get("value"));
        assertEquals("Forest Essence", values.get(UNPRICED).orElseThrow());
        game.kernel().settings().set(WoodRate.PRICE_SOURCE, "insta_sell");
        assertTrue(values.get(UNPRICED).isEmpty());
        game.kernel().settings().reset(WoodRate.PRICE_SOURCE);
        assertEquals("Forest Essence", values.get(UNPRICED).orElseThrow());
        game.prices().valuation(Valuation.MARKET);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.VALUATION));
        assertTrue(values.get(UNPRICED).isEmpty());
    }

    @Test void shardsArePricedUnderTheirBazaarProduct() {
        game.prices().bazaar("SHARD_CHAMELEON", 700, 600).bazaar("SHARD_HUMMINGBIRD", 90, 80);
        var loot = new GiftLoot(tracker, game.prices());
        assertEquals(600, loot.price("Chameleon", "instant"));
        assertEquals(700, loot.price("Chameleon", "sell_order"));
        assertEquals(80, loot.price("Hummingbird", "instant"));
        for (String tree : List.of("fig", "mangrove", "helix")) {
            assertTrue(loot.rare(tree, "Chameleon"), tree);
            assertTrue(loot.rare(tree, "Hummingbird"), tree);
        }
    }

    @Test void coinsWithoutLogsAndNotWhilePaused() {
        game.prices().bazaar("ESSENCE_FOREST", 6, 5).bazaar("FIG_LOG", 4, 2).bazaar("TENDER_WOOD", 90, 80)
                .name("TENDER_WOOD", "Tender Wood");
        open("Fig", "100");
        line(REWARD, "Forest Essence x4", "Fig Log x5", "Tender Wood x0-2");
        line(EDGE);
        assertEquals(20, tracker.session("coins"), "logs count as wood, a range only once it arrives");
        game.kernel().events().post(new ItemGained("TENDER_WOOD", "TENDER_WOOD", "Tender Wood", 1));
        assertEquals(100, tracker.session("coins"));
        var trackers = game.kernel().services().get(Trackers.class);
        trackers.setPaused(true);
        now = now.plusSeconds(30);
        open("Fig", "100");
        line(REWARD, "Forest Essence x4");
        line(EDGE);
        assertEquals(100, tracker.session("coins"));
        assertEquals(1, tracker.session("gifts"));
        trackers.setPaused(false);
    }
}
