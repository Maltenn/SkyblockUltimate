package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.garden.ComposterUpgrade.*;

class ComposterUpgradeTest {
    @TempDir Path folder;
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private final ElementLayout layout = new ElementLayout(new FixedWidthMeasurer());

    @BeforeEach void start() {
        game = ReplayHarness.withServices(folder, InstantSource.system(),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        settings = game.kernel().settings();
        values = game.session().values();
        enable("garden.composter_cost", false);
        settings.set(io.github.maltenn.skyblockultimate.api.price.BazaarTax.SETTING, 0L);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "garden", null));
        profile(1);
        game.prices().bazaar("ENCHANTED_SEEDS", 160, 80).bazaar("BIOFUEL", 3000, 2400)
                .bazaar("COMPOST", 12000, 10000).npc("LARGE_WALNUT", 150000)
                .name("ENCHANTED_WHEAT", "Enchanted Wheat");
        wheat(3800);
    }

    private void enable(String id, boolean on) {
        settings.set(Setting.toggle(id + ".enabled", true), on);
        game.kernel().features().refresh();
    }

    private void wheat(double price) {
        game.prices().bazaar("ENCHANTED_WHEAT", price, 3000);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
    }

    private void profile(int id) {
        game.accept(new Facts.Chat(GameText.of("Profile ID: 12345678-1234-1234-1234-123456789ab" + id), false));
    }

    private void open(String title) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
    }

    private void contents(String tier) {
        var items = new ArrayList<SlotItem>();
        for (var key : ComposterUpgradeSheet.Upgrade.values()) {
            String name = key.title + (items.isEmpty() ? tier : "");
            items.add(new SlotItem(items.size(), "minecraft:clay", null, 1, GameText.of(name),
                    List.of(name, "Upgrade Cost:", "100 Brass", "Enchanted Wheat x100", "", "Click to upgrade!")
                            .stream().map(GameText::of).toList()));
        }
        game.accept(new Facts.MenuContents(1, items));
    }

    private Menu menu() {
        return game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
    }

    private float panel() {
        return game.services().menuPanels().update(new MenuContents(Optional.of(menu()), List.of()),
                Themes.MODERN, layout).height();
    }

    private float hover() {
        return game.services().menuPanels().hover(menu(), menu().item(0).orElseThrow(), false,
                Themes.MODERN, layout).height();
    }

    @AfterEach void healthy() {
        assertEquals(List.of(), game.errors());
        assertTrue(game.services().itemGuard().isEmpty());
        assertTrue(game.alerts().isEmpty());
    }

    @Test void viewsAndSettings() {
        open("Composter Upgrades");
        assertEquals(0, panel());
        assertTrue(values.get(NEXT).isEmpty());
        contents("");
        assertTrue(panel() > 0);
        assertTrue(hover() > 0);
        assertEquals("Composter Speed", values.get(NEXT).orElseThrow());
        assertEquals(1, values.get(LEVEL).orElseThrow());
        assertEquals(480000, values.get(COST).orElseThrow());
        assertEquals(100, values.get(BRASS).orElseThrow());
        assertEquals(4800, values.get(GAIN).orElseThrow(), .001);
        assertEquals(360000, values.get(PAYBACK).orElseThrow());
        assertNotEquals(Element.EMPTY, ComposterUpgradeCards.hud(values));
        var slot = menu().item(0).orElseThrow();
        var tips = game.services().tooltips();
        var marks = game.services().slotOverlays();
        assertTrue(tips.iconLines(slot.lore(), false).getFirst().text().contains("4d 4h · 480k coins"));
        assertTrue(tips.iconLines(slot.lore(), true).getFirst().text().contains("+4.8k/h"));
        var mark = marks.menuSlotDecoration(slot, menu()).orElseThrow();
        assertEquals("4d", mark.text().orElseThrow());
        assertEquals(0x8056DF94, mark.highlight().orElseThrow());
        assertEquals(0x80FFAC42, marks.menuSlotDecoration(menu().item(1).orElseThrow(), menu())
                .orElseThrow().highlight().orElseThrow());
        settings.set(REFILL_HOURS, 24L);
        assertEquals("Organic Matter Cap", values.get(NEXT).orElseThrow());
        assertTrue(marks.menuSlotDecoration(slot, menu()).orElseThrow().text().isEmpty());
        settings.set(REFILL_HOURS, 0L);
        settings.set(COUNT_BRASS, false);
        assertEquals(380000, values.get(COST).orElseThrow());
        settings.set(ComposterCost.INPUT, "order");
        assertEquals(300000, values.get(COST).orElseThrow());
        settings.set(ComposterCost.OUTPUT, "order");
        assertEquals(10080, values.get(GAIN).orElseThrow(), .001);
        settings.set(SLOT_TEXT, false);
        assertTrue(marks.menuSlotDecoration(slot, menu()).orElseThrow().text().isEmpty());
        settings.set(TINT, false);
        assertTrue(marks.menuSlotDecoration(slot, menu()).isEmpty());
        settings.set(PANEL, false);
        settings.set(HOVER, false);
        settings.set(TOOLTIP, false);
        assertEquals(0, panel());
        assertEquals(0, hover());
        assertTrue(tips.iconLines(slot.lore(), false).isEmpty());
    }

    @Test void closedAndRestarted() {
        open("Composter Upgrades");
        contents("");
        var lore = menu().items().getFirst().lore();
        game.accept(new Facts.MenuClosed(1));
        assertTrue(game.services().tooltips().iconLines(lore, false).isEmpty());
        wheat(4000);
        assertEquals(500000, values.get(COST).orElseThrow());
        for (String title : List.of("Composter", "SkyBlock Menu")) {
            open(title);
            contents("");
            assertEquals(0, panel());
            assertEquals(0, hover());
        }
        profile(2);
        assertTrue(values.get(NEXT).isEmpty());
        open("Composter Upgrades");
        contents(" II");
        assertEquals(3L, values.get(LEVEL).orElseThrow());
        profile(1);
        assertEquals(1L, values.get(LEVEL).orElseThrow());
        game.services().trackers().flush();
        healthy();
        start();
        assertEquals(480000, values.get(COST).orElseThrow());
        profile(2);
        assertEquals(3L, values.get(LEVEL).orElseThrow());
    }

    @Test void purchasesAndDisable() {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("garden.composter_upgraded"), events::add);
        open("Composter Upgrades");
        contents("");
        contents(" I");
        contents(" I");
        contents(" III");
        game.accept(new Facts.MenuClosed(1));
        open("Composter Upgrades");
        contents(" IV");
        profile(2);
        contents(" V");
        assertEquals(List.of(Map.of("name", "Composter Speed", "level", 1L, "cost", 480000d,
                "brass", 100L, "priced", true)), events);
        wheat(0);
        contents(" VI");
        assertEquals(2, events.size());
        assertEquals(false, events.getLast().get("priced"));
        assertEquals(0d, events.getLast().get("cost"));
        wheat(3800);
        assertTrue(values.get(NEXT).isPresent());
        enable("garden.composter_upgrade", false);
        assertEquals(0, panel());
        assertEquals(0, hover());
        var slot = menu().items().getFirst();
        assertTrue(game.services().slotOverlays().menuSlotDecoration(slot, menu()).isEmpty());
        assertTrue(game.services().tooltips().iconLines(slot.lore(), false).isEmpty());
        for (var key : List.of(NEXT, LEVEL, BRASS, COST, GAIN, PAYBACK)) assertTrue(values.get(key).isEmpty());
        assertEquals(Element.EMPTY, ComposterUpgradeCards.hud(values));
    }

    @Test void independentCostFeature() {
        enable("garden.composter_cost", true);
        enable("garden.composter_upgrade", false);
        open("Composter Upgrades");
        contents(" I");
        var tracker = game.services().trackers().tracker(Id.of("garden.composter_cost"));
        var height = panel();
        assertTrue(height > 0);
        assertEquals("1", tracker.label("speed").orElseThrow());
        assertEquals(28800, values.get(ComposterCost.PROFIT_PER_HOUR).orElseThrow(), .001);
        enable("garden.composter_upgrade", true);
        assertTrue(panel() > height);
        settings.set(REFILL_HOURS, 24L);
        assertEquals(28800, values.get(ComposterCost.PROFIT_PER_HOUR).orElseThrow(), .001);
        assertEquals("1", tracker.label("speed").orElseThrow());
        settings.set(PANEL, false);
        assertEquals(height, panel());
    }

    @Test void lateIdentificationAndPartialButtons() {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("garden.composter_upgraded"), events::add);
        // Only a change of name withdraws the id; the first name does not.
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Apple"), false));
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Kiwi"), false));
        assertTrue(values.get(SkyblockValues.PROFILE_ID).isEmpty());
        open("Composter Upgrades");
        contents("");
        profile(3);
        assertEquals(480000, values.get(COST).orElseThrow());
        contents(" I");
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(0, "minecraft:clay", null, 1,
                GameText.of("Go Back"), List.of()))));
        assertEquals(0, panel());
        assertEquals(0, hover());
        contents(" II");
        assertTrue(events.isEmpty());
        profile(1);
        assertTrue(values.get(NEXT).isEmpty());
        profile(3);
        assertEquals(3L, values.get(LEVEL).orElseThrow());
    }

    private String text(boolean hovering) {
        var panels = game.services().menuPanels();
        if (hovering) hover();
        else panel();
        var canvas = new TextCanvas(100, 60);
        (hovering ? panels.hoverDrawList() : panels.drawList()).replay(canvas);
        return canvas.toString();
    }

    @Test void ownedStockAndTheWayToTheLastTier() {
        var table = ComposterCosts.DEFAULT;
        var speed = table.rest(ComposterUpgradeSheet.Upgrade.SPEED, 23, id -> 10);
        assertEquals(2, speed.tiers());
        assertTrue(table.rest(ComposterUpgradeSheet.Upgrade.SPEED, 25, id -> 10).items().isEmpty());
        assertTrue(table.rest(ComposterUpgradeSheet.Upgrade.SPEED, 0, id -> Double.NaN).coins().isEmpty());
        open("Composter Upgrades");
        contents("");
        assertTrue(text(false).contains("All to 25"), text(false));
        assertTrue(text(true).contains("To level 25"));
        assertTrue(text(true).contains("×100"));
        game.kernel().events().post(new InventorySnapshot(Map.of(4, new SkyblockItem("ENCHANTED_WHEAT", Optional.empty(),
                "Enchanted Wheat", List.of(), 40, Optional.empty(), "",
                false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of()))));
        assertTrue(text(true).contains("40/100"), text(true));
        assertTrue(text(true).contains("Still to buy"));
        game.accept(new Facts.MenuClosed(1));
    }

    @Test void compactMarks() {
        assertEquals("<1h", ComposterUpgradeCards.shortTime(3599));
        assertEquals("47h", ComposterUpgradeCards.shortTime(47 * 3600));
        assertEquals("2d", ComposterUpgradeCards.shortTime(48 * 3600));
        assertEquals("99d+", ComposterUpgradeCards.shortTime(100 * 86400));
    }
}
