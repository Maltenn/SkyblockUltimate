package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ComposterCostTest {
    @TempDir Path folder;
    private ReplayHarness harness;
    private Values values;
    private Settings settings;

    @BeforeEach
    void start() {
        harness = ReplayHarness.withServices(folder, InstantSource.system(),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "garden", null));
        values = harness.kernel().services().get(Values.class);
        settings = harness.kernel().services().get(Settings.class);
        settings.set(io.github.maltenn.skyblockultimate.api.price.BazaarTax.SETTING, 0L);
    }

    private List<Map<String, Object>> listen(String trigger) {
        List<Map<String, Object>> events = new ArrayList<>();
        harness.services().triggers().listen(Id.of("garden.composter_" + trigger), events::add);
        return events;
    }

    private void prices(double compost) {
        harness.prices().bazaar("COMPOST", 12000, compost);
        harness.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertEquals(List.of(), harness.errors());
    }

    private void tab(int matter, int fuel, String time) {
        var lines = List.of("Info", "Composter:", " Organic Matter: " + matter, " Fuel: " + fuel,
                " Time Left: " + time, " Stored Compost: 2");
        harness.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, lines.stream().map(GameText::of).toList()));
        assertEquals(List.of(), harness.errors());
    }

    @Test
    void ranksOnlyQuotedItemsAndUsesIndependentSides() {
        assertTrue(values.get(ComposterCost.COST_PER_COMPOST).isEmpty());
        var changes = listen("cheapest_changed");
        harness.prices().bazaar("BIOFUEL", 24000, 9000).bazaar("ENCHANTED_SEEDS", 160, 80)
                .bazaar("FINE_FLOUR", 300, 30);
        prices(10000);
        assertTrue(changes.isEmpty());
        assertEquals("Enchanted Seeds", values.get(ComposterCost.CHEAPEST_MATTER).orElseThrow());
        assertEquals("Biofuel", values.get(ComposterCost.CHEAPEST_FUEL).orElseThrow());
        assertEquals(4000 + 10000.0 / 3, values.get(ComposterCost.COST_PER_COMPOST).orElseThrow(), 0.001);
        tab(8000, 10000, "3m");
        assertEquals(32000 + 150000, values.get(ComposterCost.FILL_COST).orElseThrow());
        settings.set(ComposterCost.INPUT, "order");
        assertEquals(List.of(Map.of("kind", "matter", "item", "Fine Flour", "per_thousand", 200d)), changes);
        assertEquals(5866.667, values.get(ComposterCost.PROFIT_PER_COMPOST).orElseThrow(), 0.001);
        settings.set(ComposterCost.OUTPUT, "order");
        assertEquals(47200, values.get(ComposterCost.PROFIT_PER_HOUR).orElseThrow(), 0.001);
        harness.prices().bazaar("VOLTA", 5000, 4000);
        prices(10000);
        assertEquals("Volta", values.get(ComposterCost.CHEAPEST_FUEL).orElseThrow());
        assertEquals(2, changes.size());
        assertEquals(213 * 30 + 9 * 4000, values.get(ComposterCost.FILL_COST).orElseThrow());
    }

    @Test
    void missingQuotesWithdrawValuesAndProfileSwitchDropsStock() {
        chat("You are playing on profile: Apple");
        tab(16000, 20000, "2m");
        harness.prices().bazaar("CROPIE", 1000, 950);
        prices(25000);
        assertTrue(values.get(ComposterCost.FILL_COST).isPresent());
        prices(0);
        assertTrue(values.get(ComposterCost.PROFIT_PER_HOUR).isEmpty());
        assertTrue(values.get(ComposterCost.PROFIT_PER_COMPOST).isEmpty());
        assertTrue(values.get(ComposterCost.COST_PER_COMPOST).isPresent());
        chat("You are playing on profile: Banana");
        assertTrue(values.get(ComposterCost.EMPTY_IN).isEmpty());
        assertTrue(values.get(ComposterCost.FILL_COST).isEmpty());
        harness.prices().bazaar("CROPIE", 0, 0);
        prices(25000);
        assertTrue(values.get(ComposterCost.CHEAPEST_MATTER).isEmpty());
        assertTrue(values.get(ComposterCost.COST_PER_COMPOST).isEmpty());
    }

    @Test
    void lossRearmsOnlyAboveFivePercent() {
        var losses = listen("unprofitable");
        harness.prices().bazaar("ENCHANTED_SEEDS", 160, 80).bazaar("BIOFUEL", 3000, 2400);
        prices(7000);
        prices(5900);
        prices(5000);
        prices(6300);
        prices(5800);
        assertEquals(List.of(Map.of("profit_per_hour", -600d, "matter", "Enchanted Seeds", "fuel", "Biofuel")), losses);
        prices(6301);
        prices(5900);
        assertEquals(2, losses.size());
        String hud = GardenHud.content(values).toString();
        assertTrue(hud.contains("Compost profit/h") && hud.contains("−600 without upgrades") && hud.contains(Tone.DANGER.text().toString()));
    }

    @Test
    void lowRequiresRefillAndWarnCanBeDisabled() {
        var warnings = listen("running_low");
        tab(12000, 20000, "4m");
        assertEquals(1440, values.get(ComposterCost.EMPTY_IN).orElseThrow());
        assertEquals(List.of(Map.of("minutes", 24L, "limit", "matter")), warnings);
        String hud = GardenHud.content(values).toString();
        assertTrue(hud.contains("Composter empty in") && hud.contains(Tone.WARNING.text().toString()));
        tab(16000, 20000, "10m");
        tab(16000, 4000, "2m");
        assertEquals("fuel", values.get(ComposterCost.LIMIT).orElseThrow());
        assertEquals(1, warnings.size());
        tab(40000, 20000, "10m");
        tab(40000, 4000, "2m");
        assertEquals(2, warnings.size());
        settings.set(ComposterCost.WARN, 0L);
        tab(40000, 20000, "10m");
        tab(40000, 4000, "2m");
        assertEquals(2, warnings.size());
        assertFalse(values.get(ComposterCost.LOW).orElseThrow());
    }

    @Test
    void returningToTheGardenDoesNotRepeatAlerts() {
        chat("Profile ID: 00000000-0000-0000-0000-000000000001");
        var low = listen("running_low");
        var losses = listen("unprofitable");
        harness.prices().bazaar("ENCHANTED_SEEDS", 160, 80).bazaar("BIOFUEL", 3000, 2400);
        prices(5000);
        tab(12000, 20000, "4m");
        for (String island : List.of("hub", "garden")) {
            harness.accept(new Facts.Location(island + "1A", "SKYBLOCK", null, island, null));
            harness.ticks(40);
        }
        prices(5000);
        tab(11000, 20000, "3m");
        assertTrue(values.get(ComposterCost.LOW).orElseThrow());
        assertEquals(1, low.size());
        assertEquals(1, losses.size());
        tab(40000, 20000, "10m");
        tab(40000, 4000, "2m");
        assertEquals(2, low.size());
    }

    private void chat(String line) {
        harness.accept(new Facts.Chat(GameText.of(line), false));
    }

    private boolean panel(String title) {
        harness.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        var state = harness.kernel().services().get(SkyblockState.class);
        return harness.services().menuPanels().update(new MenuContents(state.menu(), List.of()),
                Themes.MODERN, new ElementLayout(new FixedWidthMeasurer())).height() > 0;
    }

    @Test
    void menuAndProfileLevels() {
        assertFalse(panel("SkyBlock Menu"));
        assertTrue(panel("Composter"));
        assertFalse(values.get(ComposterCost.LEVELS_KNOWN).orElseThrow());
        assertEquals(6, values.get(ComposterCost.COMPOSTS_PER_HOUR).orElseThrow());
        chat("You are playing on profile: Banana");
        assertTrue(panel("Composter Upgrades"));
        List<SlotItem> items = new ArrayList<>();
        for (String name : List.of("Composter Speed XII", "Multi Drop", "Fuel Cap XXV",
                "Organic Matter Cap IV", "Cost Reduction IX")) {
            items.add(new SlotItem(items.size(), "minecraft:clay", null, 1, GameText.of(name), List.of()));
        }
        harness.accept(new Facts.MenuContents(1, items));
        String first = "Profile ID: 00000000-0000-0000-0000-000000000001";
        chat(first);
        assertTrue(values.get(ComposterCost.LEVELS_KNOWN).orElseThrow());
        assertEquals(20.4, values.get(ComposterCost.COMPOSTS_PER_HOUR).orElseThrow(), 0.001);
        harness.accept(new Facts.MenuClosed(1));
        chat("You are playing on profile: Kiwi");
        assertFalse(values.get(ComposterCost.LEVELS_KNOWN).orElseThrow());
        chat("Profile ID: 00000000-0000-0000-0000-000000000002");
        assertEquals(6, values.get(ComposterCost.COMPOSTS_PER_HOUR).orElseThrow());
        chat("You are playing on profile: Banana");
        chat(first);
        assertEquals(20.4, values.get(ComposterCost.COMPOSTS_PER_HOUR).orElseThrow(), 0.001);
        assertEquals(List.of(), harness.errors());
    }

    @Test
    void panelRowsFetchFromSacksOrOpenTheBazaar() {
        var quote = new ComposterQuote(List.of(new ComposterQuote.Input("CROPIE", "Cropie", 2500, 100)),
                List.of(new ComposterQuote.Input("VOLTA", "Volta", 10_000, 5000)), java.util.OptionalDouble.empty());
        var parts = new java.util.IdentityHashMap<io.github.maltenn.skyblockultimate.api.ui.Element,
                io.github.maltenn.skyblockultimate.api.item.PanelPart>();
        quote.panel(true, 3, 25_000, 30_000, null, null, id -> id.equals("CROPIE") ? 7 : 0, true, parts);
        assertEquals(java.util.Set.of("gfs CROPIE 7", "bz Volta"), commands(parts));
        parts.clear();
        quote.panel(true, 3, 25_000, 30_000, null, null, id -> 0, false, parts);
        assertEquals(java.util.Set.of(), commands(parts));
        quote.panel(true, 3, 0, 0, null, null, id -> 9, true, parts);
        assertEquals(java.util.Set.of(), commands(parts), "a full tank needs nothing");
    }

    private static java.util.Set<String> commands(Map<?, io.github.maltenn.skyblockultimate.api.item.PanelPart> parts) {
        return parts.values().stream().map(part -> part.click().orElseThrow().command())
                .collect(java.util.stream.Collectors.toSet());
    }

    @Test
    void aSmallTankRearmsALongLead() {
        var warnings = listen("running_low");
        settings.set(ComposterCost.WARN, 60L);
        // Without upgrades a full tank lasts 100 minutes, less than twice the lead.
        tab(40000, 100000, "10m");
        tab(20000, 80000, "10m");
        assertEquals(1, warnings.size());
        tab(24000, 80000, "10m");
        tab(20000, 80000, "10m");
        assertEquals(1, warnings.size(), "a handful more is no refill");
        tab(40000, 100000, "10m");
        tab(20000, 80000, "10m");
        assertEquals(2, warnings.size());
    }
}
