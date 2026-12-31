package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BestCropTest {
    private ReplayHarness harness;
    private Values values;
    private Settings settings;
    private Instant now = Instant.EPOCH;

    @BeforeEach
    void start(@TempDir Path folder) {
        harness = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = harness.kernel().services().get(Values.class);
        settings = harness.kernel().services().get(Settings.class);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini70CE", "SKYBLOCK", null, "garden", null));
        profile(1);
    }

    private void profile(int n) {
        harness.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-00000000000" + n), false));
    }

    private void tab(String line) {
        harness.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY,
                List.of(GameText.of("Info"), GameText.of("Crop Milestones:"), GameText.of(" " + line))));
    }

    private void menu(int carrot) {
        harness.accept(new Facts.MenuOpened(1, GameText.of("Crop Milestones"), 54));
        harness.accept(new Facts.MenuContents(1, List.of(new SlotItem(11, "minecraft:carrot", null, 1,
                GameText.of("Carrot"), List.of(GameText.of("Total: " + carrot))))));
    }

    private boolean panel() {
        var state = harness.kernel().services().get(SkyblockState.class);
        return harness.services().menuPanels().update(new MenuContents(state.menu(), List.of()),
                Themes.MODERN, new ElementLayout(new FixedWidthMeasurer())).height() > 0;
    }

    @Test
    void settingsScreenListsAllOptions() {
        var descriptor = new GeneratedModule().modules().stream().flatMap(module -> module.features().stream())
                .filter(feature -> feature.id().equals(Id.of("garden.best_crop"))).findFirst().orElseThrow();
        assertEquals(7, descriptor.settings().get().size());
    }

    @Test
    void tierUpChangesLeaderAndProfileRestoreIsSilent() {
        List<Map<String, Object>> changes = new ArrayList<>();
        harness.services().triggers().listen(Id.of("garden.best_crop.changed"), changes::add);
        tab("Wheat 0: 97%");
        menu(0);
        assertEquals("Wheat", values.get(BestCrop.BEST).orElseThrow());
        assertTrue(values.get(BestCrop.ESTIMATED).orElseThrow());
        assertTrue(values.get(BestCrop.RANK).isEmpty());
        assertTrue(changes.isEmpty());
        var held = values.publish(SkyblockValues.HELD_ITEM);
        for (int n : List.of(100, 101)) {
            held.set(ItemReader.read(ItemReader.parseJson("{\"id\":\"THEORETICAL_HOE_WHEAT_3\",\"mined_crops\":"
                    + n + "}"), "Hoe", List.of(), 1).orElseThrow());
            now = now.plusSeconds(1);
        }
        assertEquals("Carrot", values.get(BestCrop.BEST).orElseThrow());
        assertEquals(2L, values.get(BestCrop.ETA).orElseThrow());
        assertEquals(24000L, values.get(BestCrop.XP).orElseThrow());
        assertEquals(2L, values.get(BestCrop.RANK).orElseThrow());
        assertEquals(List.of(Map.of("previous", "Wheat", "crop", "Carrot")), changes);
        settings.set(BestCrop.TOP, 1L);
        var widget = BestCrop.widget();
        assertTrue(widget.content().apply(values).toString().contains("Wheat"));
        settings.set(BestCrop.SHOW_CURRENT, false);
        assertFalse(widget.content().apply(values).toString().contains("Wheat"));
        profile(2);
        assertTrue(values.get(BestCrop.BEST).isEmpty());
        assertTrue(values.get(BestCrop.RANK).isEmpty());
        tab("Pumpkin 0: 0%");
        profile(1);
        assertEquals("Carrot", values.get(BestCrop.BEST).orElseThrow());
        assertEquals(1, changes.size());
        settings.set(BestCrop.INCLUDE_ESTIMATED, false);
        assertEquals("Wheat", values.get(BestCrop.BEST).orElseThrow());
        assertFalse(values.get(BestCrop.ESTIMATED).orElseThrow());
        assertEquals(50L, values.get(BestCrop.ETA).orElseThrow());
        assertEquals(List.of(), harness.errors());
    }

    /**
     * At 900 Farming Fortune ten times as much drops. Wheat is farmed at 180,000 an hour, a quarter of the 720,000 that 20
     * blocks a second would give, so a crop never farmed is guessed at a quarter of its own as well.
     */
    @Test
    void aCropNeverFarmedIsGuessedFromTheFortune() {
        settings.set(BestCrop.MODE, "coins");
        harness.prices().npc("WHEAT", 1).npc("CARROT_ITEM", 1);
        harness.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        menu(0);
        tab("Wheat 0: 50%");
        long flat = 2400 * MilestoneTable.CROPS.get("Carrot").total(1);
        assertEquals("Carrot", values.get(BestCrop.BEST).orElseThrow());
        assertEquals(flat, values.get(BestCrop.COINS).orElseThrow(), "nothing is known about this player");
        harness.kernel().events().post(new io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged("Stats",
                java.util.Optional.of(new io.github.maltenn.skyblockultimate.api.skyblock.TabWidget("Stats", "Stats:",
                        List.of(" Farming Fortune: 800", " Carrot Fortune: 100", " Wheat Fortune: 100"), true))));
        settings.set(BestCrop.TOP, 2L);
        assertEquals(10 * flat, values.get(BestCrop.COINS).orElseThrow());
        assertTrue(BestCrop.widget().content().apply(values).toString().contains("~"), "a guess says so");
        var tracker = harness.kernel().services().get(io.github.maltenn.skyblockultimate.api.track.Trackers.class)
                .tracker(Id.of("garden.milestones"));
        tracker.add("Wheat.rate", 180_000);
        settings.set(BestCrop.TOP, 3L);
        assertEquals(10 * flat / 4, values.get(BestCrop.COINS).orElseThrow());
        assertEquals(List.of(), harness.errors());
    }

    @Test
    void menuAndHudFollowSettingsAndMode() {
        var widget = BestCrop.widget();
        assertTrue(harness.hud().widgets().contains(widget.id()));
        assertTrue(widget.content().apply(widget.previewReader()).toString().contains("Best crop"));
        menu(1800);
        tab("Wheat 0: 50%");
        assertTrue(panel());
        assertEquals("Carrot", values.get(BestCrop.BEST).orElseThrow());
        assertTrue(widget.content().apply(values).toString().contains("XP/h"));
        settings.set(BestCrop.MODE, "next_tier");
        assertEquals("Wheat", values.get(BestCrop.BEST).orElseThrow());
        assertEquals(48000L, values.get(BestCrop.XP).orElseThrow());
        assertFalse(widget.content().apply(values).toString().contains("XP/h"));
        settings.set(BestCrop.PANEL, false);
        settings.set(BestCrop.HUD, false);
        assertFalse(panel());
        assertFalse(harness.hud().widgets().contains(widget.id()));
        settings.set(BestCrop.PANEL, true);
        assertTrue(panel());
        harness.accept(new Facts.MenuOpened(2, GameText.of("SkyBlock Menu"), 54));
        assertFalse(panel());
        assertEquals(Element.EMPTY, widget.content().apply(values));
        assertEquals(List.of(), harness.errors());
    }

    @Test
    void unknownFilteredAndFinishedAreDistinct() {
        menu(0);
        settings.set(BestCrop.INCLUDE_ESTIMATED, false);
        assertFalse(panel());
        profile(2);
        assertFalse(panel());
        tab("Wheat 46: MAX");
        assertTrue(BestCrop.widget().content().apply(values).toString().contains("All crops maxed"));
        assertTrue(values.get(BestCrop.BEST).isEmpty());
    }

    @Test
    void mostCoinsPerHourFollowsThePrices() {
        settings.set(BestCrop.MODE, "coins");
        menu(1800);
        tab("Wheat 0: 50%");
        assertTrue(panel(), "without a price the order by tier stands in");
        harness.prices().npc("WHEAT", 40).npc("CARROT_ITEM", 3);
        harness.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertEquals("Wheat", values.get(BestCrop.BEST).orElseThrow());
        long wheat = values.get(BestCrop.COINS).orElseThrow();
        assertTrue(BestCrop.widget().content().apply(values).toString().contains("coins/h"));
        harness.prices().bazaar("CARROT_ITEM", 60, 50);
        harness.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertEquals("Carrot", values.get(BestCrop.BEST).orElseThrow());
        assertTrue(values.get(BestCrop.COINS).orElseThrow() > wheat);
        assertEquals(List.of(), harness.errors());
    }

    @Test
    void eachCropOfTheMenuSaysWhatIsLeftToTheLastTier() {
        menu(1800);
        var menu = harness.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        var lines = harness.services().tooltips().menuLines(menu, menu.items().getFirst());
        assertEquals(1, lines.size());
        assertTrue(lines.getFirst().line().text().startsWith("To tier 46: "), lines.toString());
        assertEquals("", BestCrop.average(Map.of("Wheat", 5L)));
    }
}
