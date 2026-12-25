package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.features.garden.FarmingRate.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.ItemGained;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.PetHistory;
import io.github.maltenn.skyblockultimate.api.skyblock.PetReading;
import io.github.maltenn.skyblockultimate.api.skyblock.PurseChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class IncomeReadingsTest {
    private static final String PROFILE = "12345678-1234-1234-1234-123456789ab1";
    private ReplayHarness game;
    private Values values;
    private ValuePublisher<SkyblockItem> held;
    private Instant now = Instant.EPOCH;
    private Tracker tracker;

    @BeforeEach void start(@TempDir Path folder) {
        var module = new GeneratedModule().modules().getFirst();
        game = ReplayHarness.withServices(folder, () -> now, new ModuleDescriptor(module.id(), module.dependsOn(),
                module.features().stream().filter(f -> f.id().equals(Id.of("garden.farming"))).toList()));
        values = game.session().values();
        tracker = game.kernel().services().get(Trackers.class).tracker(Id.of("garden.income"));
        held = values.publish(SkyblockValues.HELD_ITEM);
        game.prices().npc("WHEAT", 2).bazaar("WHEAT", 5, 3).npc("SEEDS", 1).name("SEEDS", "Seeds")
                .npc("RED_MUSHROOM", 4).name("RED_MUSHROOM", "Red Mushroom").npc("BROWN_MUSHROOM", 6)
                .npc("CROPIE", 100).name("CROPIE", "Cropie").name("KNOT", "Cane Knot").npc("KNOT", 10);
        game.warp("mini1", "garden", "Apple", PROFILE);
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void hoe(String uuid, int count, String reforge) {
        held.set(ItemReader.read(ItemReader.parseJson("{\"id\":\"THEORETICAL_HOE_WHEAT_3\",\"uuid\":\""
                + uuid + "\",\"modifier\":\"" + reforge + "\",\"mined_crops\":" + count + "}"),
                "Hoe", List.of(), 1).orElseThrow());
    }

    private void carrot(int second, int level) {
        now = Instant.ofEpochSecond(second);
        held.set(ItemReader.read(ItemReader.parseJson("""
                {"id":"THEORETICAL_HOE_CARROT_3","enchantments":{"replenish":%s},"farmed_cultivating":%s}
                """.formatted(level, second * 10)), "Hoe", List.of(), 1).orElseThrow());
    }

    @Test void plantingFollowsToolAndPriceAndOnlyAppearsInDetails() {
        game.prices().npc("CARROT_ITEM", 2).bazaar("CARROT_ITEM", 5, 3);
        var blocks = values.publish(BlocksPerSecond.CROP);
        blocks.set("Potato");
        values.publish(BlocksPerSecond.BPS).set(4.0);
        carrot(0, 1);
        carrot(1, 1);
        assertEquals(0, values.get(REPLANTING).orElseThrow());
        blocks.set("Carrot");
        carrot(2, 1);
        assertEquals(43_200, values.get(REPLANTING).orElseThrow());
        assertEquals(64_800, values.get(COINS_PER_HOUR).orElseThrow());
        assertEquals(values.get(COINS_PER_HOUR), values.get(INCOME));
        assertTrue(values.get(ESTIMATED).orElseThrow());
        assertFalse(GardenHud.content(values).toString().contains("Replanting"));
        values.publish(HudWidget.EXPANDED).set(true);
        String detail = GardenHud.content(values).toString();
        assertTrue(detail.contains("Replanting") && detail.contains("~") && detail.contains("−43"), detail);
        game.kernel().settings().set(PRICE_SOURCE, "npc");
        assertEquals(28_800, values.get(REPLANTING).orElseThrow());
        assertEquals(43_200, values.get(INCOME).orElseThrow());
        assertEquals(values.get(SPLIT), IncomeReadings.last(tracker, "Carrot", "npc"));
        carrot(3, 0);
        assertTrue(values.get(REPLANTING).isEmpty());
        carrot(4, 0);
        assertEquals(72_000, values.get(INCOME).orElseThrow());
        assertFalse(GardenHud.content(values).toString().contains("Replanting"));
        carrot(5, 1);
        assertTrue(values.get(INCOME).isEmpty());
        carrot(6, 1);
        var saved = values.get(SPLIT);
        assertEquals(28_800, saved.orElseThrow().replanting());
        held.clear();
        // The rate stays until idle, so its cost stays too: a vacuum in hand must not raise the profit.
        assertEquals(28_800, values.get(REPLANTING).orElseThrow());
        carrot(7, 1);
        carrot(8, 1);
        assertEquals(saved, values.get(SPLIT));
        game.warp("mini2", "garden", "Apple", PROFILE);
        assertTrue(values.get(REPLANTING).isEmpty());
        assertTrue(values.get(INCOME).isEmpty());
        assertEquals(saved, IncomeReadings.last(tracker, "Carrot", "npc"));
    }

    private void valuation(Valuation next) {
        game.prices().valuation(next);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.VALUATION));
    }

    @Test void automaticFollowsTheProfileAndAChosenSourceWins() {
        farm(0);
        farm(10);
        assertEquals("insta_sell", values.get(SOURCE).orElseThrow());
        assertEquals(108_000, values.get(COINS_PER_HOUR).orElseThrow());
        valuation(Valuation.NPC);
        assertEquals("npc", values.get(SOURCE).orElseThrow());
        assertEquals(72_000, values.get(COINS_PER_HOUR).orElseThrow());
        assertEquals("auto", game.kernel().settings().get(PRICE_SOURCE));
        for (String chosen : List.of("insta_sell", "sell_order")) {
            game.kernel().settings().set(PRICE_SOURCE, chosen);
            assertEquals(chosen, values.get(SOURCE).orElseThrow());
        }
        assertEquals(180_000, values.get(COINS_PER_HOUR).orElseThrow());
        valuation(Valuation.MARKET);
        assertEquals(180_000, values.get(COINS_PER_HOUR).orElseThrow());
        game.kernel().settings().reset(PRICE_SOURCE);
        assertEquals(108_000, values.get(COINS_PER_HOUR).orElseThrow());
    }

    @Test void aSavedSourceStaysAChoice() {
        game.kernel().settings().loadJson("{\"_version\":1,\"garden.farming.price_source\":\"insta_sell\"}");
        game.prices().valuation(Valuation.NPC);
        game.warp("mini2", "garden", "Apple", PROFILE);
        farm(20);
        farm(30);
        assertEquals("insta_sell", values.get(SOURCE).orElseThrow());
        assertEquals(108_000, values.get(COINS_PER_HOUR).orElseThrow());
        assertTrue(game.kernel().settings().toJson().contains("insta_sell"));
    }

    @Test void clicksGoRoundAndEndOnAutomatic() {
        var settings = game.kernel().settings();
        for (var profile : Map.of(Valuation.MARKET, List.of("sell_order", "npc", "auto"),
                Valuation.NPC, List.of("insta_sell", "sell_order", "auto")).entrySet()) {
            game.prices().valuation(profile.getKey());
            for (String next : profile.getValue()) {
                settings.set(PRICE_SOURCE, FarmingRate.clicked(settings, game.prices()));
                assertEquals(next, settings.get(PRICE_SOURCE));
            }
        }
    }

    @Test void aWarpWithALateProfileKeepsNpcPricesAndUnknownStaysUnknown() {
        game.prices().valuation(Valuation.NPC).npc("KNOT", 0).bazaar("KNOT", 900, 800);
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "garden", null));
        farm(20);
        farm(30);
        assertEquals(72_000, values.get(COINS_PER_HOUR).orElseThrow());
        chat("Profile ID: " + PROFILE);
        farm(40);
        farm(50);
        chat("RARE CROP! Cane Knot (+137.6)");
        assertEquals(0, values.get(INCOME_RARE).orElseThrow());
        assertEquals(List.of("Cane Knot"), values.get(SPLIT).orElseThrow().missing());
        assertEquals(values.get(SPLIT), IncomeReadings.last(tracker, "Wheat", "npc"));
        assertTrue(IncomeReadings.last(tracker, "Wheat", "insta_sell").isEmpty());
        game.prices().npc("WHEAT", 0);
        farm(60);
        assertTrue(values.get(COINS_PER_HOUR).isEmpty(), "no silent market price");
    }

    @Test void aPauseNeverRaisesTheProfitByDroppingThePlantingCost() {
        game.prices().npc("CARROT_ITEM", 2);
        game.kernel().settings().set(PRICE_SOURCE, "npc");
        var crop = values.publish(BlocksPerSecond.CROP);
        var speed = values.publish(BlocksPerSecond.BPS);
        crop.set("Carrot");
        speed.set(4.0);
        for (int second = 0; second <= 10; second++) carrot(second, 1);
        assertEquals(43_200, values.get(INCOME).orElseThrow());
        now = Instant.ofEpochSecond(16);
        // Blocks/s ends its run after five seconds, the card lives for twenty.
        crop.clear();
        speed.clear();
        game.ticks(20);
        assertEquals(27_000, values.get(INCOME).orElseThrow());
        assertEquals(18_000, values.get(REPLANTING).orElseThrow());
        // Back on the field: blocks/s needs a second to read again, then leads.
        carrot(17, 1);
        assertTrue(values.get(REPLANTING).orElseThrow() > 0);
        crop.set("Carrot");
        speed.set(2.0);
        carrot(18, 1);
        assertEquals(14_400, values.get(REPLANTING).orElseThrow());
        now = Instant.ofEpochSecond(40);
        game.ticks(20);
        assertTrue(values.get(REPLANTING).isEmpty());
        speed.clear();
        carrot(41, 1);
        carrot(42, 1);
        assertEquals(0, values.get(REPLANTING).orElseThrow(), "an old pace is no estimate for a new session");
    }

    @Test void oldSplitsKeepTheirTotalsAndEstimates() {
        tracker.setLabel("wheat", "npc 100 0 0 -42 0\nCropie");
        var old = IncomeReadings.last(tracker, "Wheat", "npc").orElseThrow();
        assertEquals(142, old.total());
        assertTrue(old.estimated());
        assertEquals(0, old.replanting());
        assertEquals(List.of("Cropie"), old.missing());
    }

    private void farm(int second) {
        now = Instant.ofEpochSecond(second);
        hoe("a", second * 10, "bountiful");
    }

    private void chat(String line) { game.accept(new Facts.Chat(GameText.of(line), false)); }

    private void sack() {
        game.accept(new Facts.Chat(GameText.of("[Sacks] +6 items. (Last 10s.)"), false,
                List.of("+2 Red Mushroom (Agronomy Sack)\n+4 Seeds (Agronomy Sack)")));
    }

    @Test void combinedMeasuredTotalAndPriceSwitchKeepTheOriginalCounter() {
        farm(0);
        sack();
        game.kernel().events().post(PetReading.identity("Mooshroom Cow", 100, false));
        farm(5);
        game.kernel().events().post(new PurseChanged(0, 5));
        game.kernel().events().post(new ItemGained("RED_MUSHROOM", "RED_MUSHROOM", "Red Mushroom", 2));
        farm(10);
        game.kernel().events().post(new PurseChanged(5, 12));
        sack();
        chat("RARE CROP! Cropie (+97)");
        assertEquals(108_000, values.get(COINS_PER_HOUR).orElseThrow());
        assertEquals(4320, values.get(INCOME_BOUNTIFUL).orElseThrow());
        assertEquals(2880, values.get(INCOME_MOOSHROOM).orElseThrow());
        assertEquals(1440, values.get(INCOME_SEEDS).orElseThrow());
        assertEquals(36_000, values.get(INCOME_RARE).orElseThrow());
        assertEquals(152_640, values.get(INCOME).orElseThrow());
        assertFalse(values.get(ESTIMATED).orElseThrow());
        assertFalse(GardenHud.content(values).toString().contains("Bountiful"));
        values.publish(HudWidget.HOVERED).set(true);
        assertTrue(GardenHud.content(values).toString().contains("Bountiful"));
        game.kernel().settings().set(PRICE_SOURCE, "npc");
        assertEquals(72_000, values.get(COINS_PER_HOUR).orElseThrow());
        assertEquals(116_640, values.get(INCOME).orElseThrow());
        assertEquals(4320, values.get(INCOME_BOUNTIFUL).orElseThrow());
        for (var option : List.of(BOUNTIFUL, MOOSHROOM, SEEDS, RARE_CROPS)) game.kernel().settings().set(option, false);
        assertEquals(72_000, values.get(INCOME).orElseThrow());
    }

    @Test void pestMoneyDonationsAndFeverStayOutButPestLinkedRareCropsCount() {
        farm(0);
        farm(9);
        game.kernel().events().post(new PurseChanged(0, 10));
        farm(10);
        chat(PestLootPatterns.LOOT.examples().getFirst());
        game.kernel().events().post(new PurseChanged(10, 2010));
        chat("RARE CROP! Cropie (+97) (automatically donated)");
        chat(PestLootPatterns.RARE.examples().getFirst());
        chat(FarmEventPatterns.DROP.examples().getFirst());
        chat("RARE CROP! Cane Knot (+137.6)");
        chat("VERY RARE CROP! Burrowing Spores");
        assertEquals(3600, values.get(INCOME_RARE).orElseThrow());
        assertEquals(7200, values.get(INCOME_BOUNTIFUL).orElseThrow());
        assertEquals(List.of("Burrowing Spores"), values.get(SPLIT).orElseThrow().missing());
        values.publish(HudWidget.EXPANDED).set(true);
        var text = GardenHud.content(values).toString();
        assertTrue(text.contains("~") && text.contains("Burrowing Spores") && text.contains("No price"));
        assertEquals(108_000, values.get(COINS_PER_HOUR).orElseThrow());
    }

    @Test void theCowIsKnownWhenTheTabNamedItBeforeTheProfileOrDaysAgo() {
        now = Instant.ofEpochSecond(100);
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "garden", null));
        game.kernel().events().post(PetReading.identity("Mooshroom Cow", 100, false));
        chat("You are playing on profile: Apple");
        chat("Profile ID: " + PROFILE);
        farm(110);
        farm(120);
        game.kernel().events().post(new ItemGained("RED_MUSHROOM", "RED_MUSHROOM", "Red Mushroom", 2));
        farm(121);
        assertTrue(values.get(INCOME_MOOSHROOM).orElseThrow() > 0);

        game.kernel().services().get(PetHistory.class).remember(PROFILE, PetReading.identity("Mooshroom Cow", 100, false));
        game.warp("mini3", "garden", "Apple", PROFILE);
        farm(130);
        farm(140);
        game.kernel().events().post(new ItemGained("RED_MUSHROOM", "RED_MUSHROOM", "Red Mushroom", 2));
        farm(141);
        assertTrue(values.get(INCOME_MOOSHROOM).orElseThrow() > 0);
        game.kernel().events().post(PetReading.identity("Elephant", 100, false));
        assertEquals(0, values.get(INCOME_MOOSHROOM).orElseThrow());
        chat("Profile ID: " + PROFILE.replace("ab1", "ab2"));
        farm(150);
        farm(160);
        assertEquals(0, values.get(INCOME_MOOSHROOM).orElseThrow());
    }

    @Test void noCropQuoteStillShowsOnlyTheKnownBonus() {
        held.set(ToolCheckTest.tool("MELON_DICER", 10));
        now = now.plusSeconds(1);
        held.set(ToolCheckTest.tool("MELON_DICER", 20));
        assertTrue(values.get(COINS_PER_HOUR).isEmpty());
        assertTrue(values.get(INCOME).isEmpty());
        chat("RARE CROP! Cropie (+97)");
        assertEquals(360_000, values.get(INCOME).orElseThrow());
        assertEquals(List.of("Melon"), values.get(SPLIT).orElseThrow().missing());
        assertEquals(values.get(SPLIT), IncomeReadings.last(tracker, "Melon", "insta_sell"));
        assertTrue(values.get(COINS_PER_HOUR).isEmpty());
    }

    @Test void reforgeAndToolChangesIdleWarpAndProfile() {
        farm(0);
        farm(10);
        hoe("a", 100, "blessed");
        assertEquals(0, values.get(INCOME_BOUNTIFUL).orElseThrow());
        assertEquals(108_000, values.get(COINS_PER_HOUR).orElseThrow());
        hoe("b", 200, "bountiful");
        assertTrue(values.get(INCOME).isEmpty());
        now = now.plusSeconds(1);
        hoe("b", 210, "bountiful");
        assertEquals(7200, values.get(INCOME_BOUNTIFUL).orElseThrow());
        now = now.plusSeconds(20);
        game.ticks(20);
        for (var key : List.of(INCOME, COINS_PER_HOUR, ESTIMATED, INCOME_BOUNTIFUL, INCOME_SEEDS,
                INCOME_MOOSHROOM, INCOME_RARE, SPLIT)) assertTrue(values.get(key).isEmpty());
        game.warp("mini2", "garden", "Apple", PROFILE);
        assertTrue(values.get(INCOME).isEmpty());
        assertEquals(7200, IncomeReadings.last(tracker, "Wheat", "insta_sell").orElseThrow().bountiful().coins());
        assertTrue(IncomeReadings.last(tracker, "Carrot", "insta_sell").isEmpty());
        farm(32);
        farm(42);
        game.kernel().events().post(new InventorySnapshot(Map.of(0, ToolCheckTest.tool("SEEDS", 100))));
        sack();
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("Purse: 10,000"))));
        game.ticks(20);
        assertTrue(values.get(SPLIT).orElseThrow().seeds().estimated());
        assertTrue(values.get(SPLIT).orElseThrow().bountiful().estimated());
        chat("Profile ID: 12345678-1234-1234-1234-123456789ab2");
        assertTrue(values.get(INCOME).isEmpty());
        assertTrue(IncomeReadings.last(tracker, "Wheat", "insta_sell").isEmpty());
        tracker.setLabel("wheat", "npc 1 bad 3 4 5");
        assertTrue(IncomeReadings.last(tracker, "Wheat", "npc").isEmpty());
    }

    @Test void harvestedCropsAddUpToCoins() {
        game.prices().npc("CARROT_ITEM", 2).bazaar("CARROT_ITEM", 5, 3);
        for (int second = 0; second <= 30; second++) {
            carrot(second, 0);
            game.ticks(20);
        }
        assertEquals(300 * 3, tracker.total("coins"), 60);
        // Standing still earns nothing, whatever pace the card still shows.
        double before = tracker.total("coins");
        for (int second = 31; second <= 60; second++) {
            now = Instant.ofEpochSecond(second);
            game.ticks(20);
        }
        assertEquals(before, tracker.total("coins"), 60);
    }
}
