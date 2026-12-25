package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.domain.item.ItemReader;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CropMilestonesTest {
    @TempDir
    Path folder;
    private ReplayHarness harness;
    private CropMilestones crops;
    private Values values;
    private Instant now = Instant.EPOCH;

    @BeforeEach
    void start() {
        harness = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        var services = harness.kernel().services();
        values = services.get(Values.class);
        crops = new CropMilestones(services.get(Trackers.class).tracker(Id.of("test")), harness.services().triggers());
    }

    private static SkyblockItem hoe(String uuid, long count) {
        return ItemReader.read(ItemReader.parseJson("{\"id\":\"THEORETICAL_HOE_WHEAT_3\",\"uuid\":\"" + uuid
                + "\",\"mined_crops\":999,\"farmed_cultivating\":" + count + "}"), "Hoe", List.of(), 1).orElseThrow();
    }

    private void profile(int suffix) {
        harness.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-00000000000" + suffix), false));
    }

    private static SkyblockItem flowerHoe(String flower, long count) {
        return ItemReader.read(ItemReader.parseJson("{\"id\":\"THEORETICAL_HOE_" + flower
                + "_3\",\"mined_crops\":" + count + "}"), "Hoe", List.of(), 1).orElseThrow();
    }

    @Test
    void flowerIconsAndProgressFollowTheCropAcrossNightfallAndToolChanges() {
        var held = values.publish(SkyblockValues.HELD_ITEM);
        now = Instant.ofEpochSecond(SkyblockCalendar.EPOCH_SECOND + 18 * SkyblockCalendar.HOUR_SECONDS - 2);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini70CE", "SKYBLOCK", null, "garden", null));
        harness.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Info"),
                GameText.of("Crop Milestones:"), GameText.of(" Sunflower 1: 0%"),
                GameText.of(" Moonflower 2: 0%"), GameText.of(" Wild Rose 3: 0%"))));
        record Flower(String tool, String name, String icon, long tier) {}
        for (Flower flower : List.of(new Flower("SUNFLOWER", "Sunflower", "sunflower", 1),
                new Flower("SUNFLOWER", "Moonflower", "blue_orchid", 2),
                new Flower("WILD_ROSE", "Wild Rose", "rose_bush", 3))) {
            long counter = now.getEpochSecond();
            held.set(flowerHoe(flower.tool(), counter));
            assertTrue(values.get(FarmingRate.TIER).isEmpty());
            now = now.plusSeconds(1);
            held.set(flowerHoe(flower.tool(), counter + 1));
            assertEquals(flower.name(), values.get(FarmingRate.CROP).orElseThrow());
            assertEquals(flower.icon(), values.get(FarmingRate.CROP_ICON).orElseThrow());
            assertEquals(flower.tier(), values.get(FarmingRate.TIER).orElseThrow());
            now = now.plusSeconds(1);
        }
    }

    @Test
    void liveCountMenuCorrectionTierUpAndProfileRestore() {
        var held = values.publish(SkyblockValues.HELD_ITEM);
        harness.prices().bazaar("WHEAT", 7, 5.5);
        List<Map<String, Object>> alerts = new ArrayList<>();
        harness.services().triggers().listen(Id.of("garden.milestone.tier_up"), alerts::add);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini70CE", "SKYBLOCK", null, "garden", null));
        profile(1);
        harness.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY,
                List.of(GameText.of("Info"), GameText.of("Crop Milestones:"), GameText.of(" Wheat 1: 50%"))));
        held.set(hoe("a", 500));
        now = now.plusSeconds(5);
        held.set(hoe("a", 510));
        assertEquals(1L, values.get(FarmingRate.TIER).orElseThrow());
        assertEquals(70.0, values.get(FarmingRate.PERCENT).orElseThrow());
        assertEquals(15L, values.get(FarmingRate.LEFT).orElseThrow());
        assertEquals(8L, values.get(FarmingRate.ETA).orElseThrow());
        assertEquals("wheat", values.get(FarmingRate.CROP_ICON).orElseThrow());
        assertEquals("insta_sell", values.get(FarmingRate.SOURCE).orElseThrow());
        assertEquals(39_600L, values.get(FarmingRate.COINS_PER_HOUR).orElseThrow());
        harness.kernel().services().get(Settings.class).set(FarmingRate.PRICE_SOURCE, "sell_order");
        assertEquals("sell_order", values.get(FarmingRate.SOURCE).orElseThrow());
        assertEquals(50_400L, values.get(FarmingRate.COINS_PER_HOUR).orElseThrow());
        assertEquals(8L, values.get(FarmingRate.ETA).orElseThrow());
        String panel = GardenHud.content(values).toString();
        assertTrue(panel.contains("Profit/h") && panel.contains("Fastest tier"), panel);
        assertTrue(panel.contains("To tier 2") && panel.contains("15 crops") && panel.contains("8s"), panel);
        harness.accept(new Facts.MenuOpened(1, GameText.of("Crop Milestones"), 54));
        harness.accept(new Facts.MenuContents(1, List.of(new SlotItem(11, "minecraft:wheat", null, 1,
                GameText.of("Wheat 1"), List.of(GameText.of("Total: 60"))))));
        assertEquals(20L, values.get(FarmingRate.LEFT).orElseThrow());
        harness.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Info"),
                GameText.of("Crop Milestones:"), GameText.of(" Wheat 1: 50%"), GameText.of(" Potato 46: MAX"))));
        assertEquals(20L, values.get(FarmingRate.LEFT).orElseThrow());
        assertTrue(alerts.isEmpty());
        now = now.plusSeconds(10);
        held.set(hoe("a", 530));
        assertEquals(List.of(Map.of("crop", "Wheat", "tier", 2)), alerts);
        assertEquals("Wheat in 40s", values.get(FarmingRate.BEST).orElseThrow());
        held.set(hoe("b", 10000));
        assertTrue(values.get(FarmingRate.ETA).isEmpty());
        assertTrue(values.get(FarmingRate.CROP_ICON).isEmpty());
        assertEquals("sell_order", values.get(FarmingRate.SOURCE).orElseThrow());
        profile(2);
        assertTrue(values.get(FarmingRate.BEST).isEmpty());
        profile(1);
        assertEquals("Wheat in 40s", values.get(FarmingRate.BEST).orElseThrow());
        assertEquals(List.of(), harness.errors());
    }

    @Test
    void parsesMultipleWordsAndMaxAndIgnoresStaleTab() {
        crops.tab("\ue051 Cocoa Beans 31: 68.5%");
        assertEquals(68.5, crops.progress("Cocoa Beans").orElseThrow().percent(), 0.001);
        crops.tab("Potato 46: MAX");
        assertEquals(0, crops.progress("Potato").orElseThrow().remaining());
        crops.tab("Wheat 99: 5%");
        crops.menu("Wheat 1", List.of("Total: 2,34"));
        assertTrue(crops.progress("Wheat").isEmpty());
        crops.menu("Milestone", List.of("Harvest Cocoa Beans on your", "Total: 1.5M"));
        assertEquals(MilestoneTable.CROPS.get("Cocoa Beans").progress(1_500_000),
                crops.progress("Cocoa Beans").orElseThrow());
        crops.menu("Milestone", List.of("Harvest Melon Slice on your Garden", "Total: 36,967,397"));
        crops.tab("Melon 1: 2%");
        assertEquals(MilestoneTable.CROPS.get("Melon").progress(36_967_397), crops.progress("Melon").orElseThrow());
        Menu menu = new Menu("crop_milestones", "Crop Milestones", Optional.empty(), 54, List.of());
        assertEquals("31", CropMilestones.icon("Cocoa Beans 31", menu).orElseThrow().text().orElseThrow());
        assertTrue(CropMilestones.icon("Page 2", menu).isEmpty());
        // Live names carry Roman tiers (2026-12-14 recording).
        assertEquals("23", CropMilestones.icon("Wheat XXIII", menu).orElseThrow().text().orElseThrow());
        assertEquals("45", CropMilestones.icon("Potato XLV", menu).orElseThrow().text().orElseThrow());
        assertEquals("21", CropMilestones.icon("Melon Slice XXI", menu).orElseThrow().text().orElseThrow());
        assertEquals("35", CropMilestones.icon("Moonflower XXXV", menu).orElseThrow().text().orElseThrow());
        assertTrue(CropMilestones.icon("Go Back", menu).isEmpty());
        assertEquals(46, CropMilestones.tier("XLVI"));
        assertEquals(19, CropMilestones.tier("XIX"));
    }

    @Test
    void lateProfileKeepsMenuCorrectionOverStoredCountAndRepeatedTab() {
        crops.profile(true);
        crops.menu("Wheat 2", List.of("Total: 90"));
        crops.profile(false);
        crops.tab("Wheat 1: 90%");
        crops.menu("Wheat 1", List.of("Total: 50"));
        crops.profile(true);
        crops.tab("Wheat 1: 90%");
        assertEquals(30, crops.progress("Wheat").orElseThrow().remaining());
    }

    @Test
    void fastestUsesIndividualRatesAndLabelsFallback() {
        crops.tab("Wheat 0: 0%");
        crops.tab("Potato 46: MAX");
        assertEquals("Wheat in ~2s", crops.best());
        crops.menu("Carrot 0", List.of("Total: 0"));
        crops.harvest("Wheat", 1, 3600);
        crops.harvest("Carrot", 10, 36000);
        assertEquals("Carrot in 9s", crops.best());
        crops.harvest("Wheat", 27, 3600);
        assertEquals("Wheat in 2s", crops.best());
        crops.tab("Wheat 46: MAX");
        assertEquals("Carrot in 9s", crops.best());
    }

    @Test
    void aStrayCropAfterAPauseIsNoPace() {
        var held = values.publish(SkyblockValues.HELD_ITEM);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini70CE", "SKYBLOCK", null, "garden", null));
        profile(1);
        var tracker = harness.kernel().services().get(Trackers.class).tracker(Id.of("garden.milestones"));
        held.set(hoe("a", 0));
        for (int i = 1; i <= 30; i++) {
            now = now.plusSeconds(1);
            held.set(hoe("a", 20 * i));
        }
        assertEquals(72_000, tracker.total("Wheat.rate"), 0.5);
        // Five minutes at the Desk, then one more crop.
        now = now.plusSeconds(300);
        held.set(hoe("a", 612));
        assertEquals(43_200L, values.get(FarmingRate.PER_HOUR).orElseThrow());
        assertEquals(72_000, tracker.total("Wheat.rate"), 0.5);
        for (int i = 1; i <= 10; i++) {
            now = now.plusSeconds(1);
            held.set(hoe("a", 612 + 10 * i));
        }
        assertEquals(36_655, tracker.total("Wheat.rate"), 1);
        // The same right after a warp, before the profile id is known.
        harness.accept(new Facts.Connection(true));
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini71CE", "SKYBLOCK", null, "garden", null));
        assertTrue(values.get(SkyblockValues.PROFILE_ID).isEmpty());
        now = now.plusSeconds(4);
        held.set(hoe("a", 713));
        now = now.plusSeconds(4);
        held.set(hoe("a", 714));
        profile(1);
        assertEquals(36_655, tracker.total("Wheat.rate"), 1);
    }

    @Test
    void aCountFromBeforeTheTierWasSavedGetsItsTier() {
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini70CE", "SKYBLOCK", null, "garden", null));
        profile(2);
        var tracker = harness.kernel().services().get(Trackers.class).tracker(Id.of("garden.milestones"));
        tracker.add("Wheat", MilestoneTable.CROPS.get("Wheat").total(12) + 1);
        harness.accept(new Facts.Connection(true));
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini71CE", "SKYBLOCK", null, "garden", null));
        profile(2);
        assertEquals(13, tracker.total("Wheat.tier"), 0);
    }
}
