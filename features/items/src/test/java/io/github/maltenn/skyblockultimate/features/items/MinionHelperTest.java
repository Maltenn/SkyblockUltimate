package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.MinionHelper.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockUsed;
import io.github.maltenn.skyblockultimate.api.world.EntityUsed;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.core.hud.HudSpace;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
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

class MinionHelperTest {
    private static final Id ID = Id.of("items.minion_helper");
    private ReplayHarness game;
    private Values values;
    private long now = 1000;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.ofEpochMilli(now),
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.showEveryCard();
        values = game.session().values();
        game.prices().name("SNOW_BLOCK", "Snow Block").bazaar("SNOW_BLOCK", 10, 8);
        location("hub");
        profile(1);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void profile(int n) {
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Profile" + n), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-00000000000" + n), false));
    }

    private void click(int x) {
        game.kernel().events().post(new EntityUsed(x, new Vec3(x, 70, 2), List.of(), now));
    }

    private void visit() {
        game.accept(new Facts.MenuOpened(1, GameText.of("Chicken Minion XI"), 54));
        game.accept(new Facts.MenuClosed(1));
    }

    private List<Shape.Outline> marks() {
        return game.services().worldShapes().shapes().stream().filter(Shape.Outline.class::isInstance)
                .map(Shape.Outline.class::cast).toList();
    }

    @Test
    void requiresFreshEntityUseOnIsland() {
        location("dynamic");
        click(1);
        visit();
        assertTrue(marks().isEmpty());
        game.kernel().settings().set(MARK_OPENED, true);
        click(2);
        game.kernel().events().post(new BlockUsed("minecraft:chest", new Vec3(3, 70, 2), now));
        visit();
        click(3);
        now += 1100;
        visit();
        click(4);
        game.accept(new Facts.MenuOpened(1, GameText.of("Chest"), 27));
        game.accept(new Facts.MenuClosed(1));
        visit();
        location("hub");
        click(5);
        visit();
        assertTrue(marks().isEmpty());
        assertTrue(values.get(OPENED).isEmpty());
    }

    @Test
    void reopeningBrightensAndRefreshesOnlyThatPlace() {
        location("dynamic");
        game.kernel().settings().set(MARK_OPENED, true);
        game.kernel().settings().set(MARK_COLOR, "ABCDEF");
        click(1);
        visit();
        click(2);
        visit();
        now += 5000;
        click(1);
        visit();
        assertEquals(2L, values.get(OPENED).orElseThrow());
        assertEquals(1, marks().getLast().box().center().x());
        assertEquals(0xFFABCDEF, marks().getLast().argb());
        assertEquals(0x80ABCDEF, marks().getFirst().argb());
        assertTrue(marks().stream().noneMatch(m -> m.throughWalls() || m.filled()));
        now += 55000;
        game.ticks(5);
        assertEquals(1L, values.get(OPENED).orElseThrow());
        now += 5000;
        game.ticks(5);
        assertTrue(marks().isEmpty());
        assertTrue(values.get(OPENED).isEmpty());
    }

    @Test
    void capSwitchAndWarp() {
        location("dynamic");
        game.kernel().settings().set(MARK_OPENED, true);
        for (int x = 1; x <= 61; x++) {
            click(x);
            visit();
        }
        assertEquals(60L, values.get(OPENED).orElseThrow());
        assertEquals(2, marks().getFirst().box().center().x());
        game.kernel().settings().set(MARK_OPENED, false);
        assertTrue(marks().isEmpty());
        game.kernel().settings().set(MARK_OPENED, true);
        click(1);
        visit();
        location("hub");
        assertTrue(marks().isEmpty());
        location("dynamic");
        click(2);
        visit();
        assertEquals(1, marks().size());
        game.warp("mini2A", "dynamic", "Profile1", "00000000-0000-0000-0000-000000000001");
        assertTrue(marks().isEmpty());
        assertTrue(values.get(OPENED).isEmpty());
    }

    private void location(String island) {
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, island, null));
    }

    private void enabled(boolean on) {
        game.kernel().settings().set(Setting.toggle("items.minion_helper.enabled", true), on);
        game.kernel().features().refresh();
    }

    private SlotItem icon(int slot, String name, String... lines) {
        return new SlotItem(slot, "minecraft:player_head", null, 1, GameText.of(name),
                List.of(lines).stream().map(GameText::of).toList());
    }

    private Menu open(String title, SlotItem... slots) {
        game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(1, List.of(slots)));
        return game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
    }

    private String draw(Menu menu, int slot) {
        var panels = game.services().menuPanels();
        var canvas = new TextCanvas(160, 80);
        var layout = new ElementLayout(new FixedWidthMeasurer());
        if (slot < 0) {
            panels.update(new MenuContents(Optional.of(menu), List.of()), Themes.MODERN, layout);
            panels.drawList().replay(canvas);
        } else {
            panels.hover(menu, menu.item(slot).orElseThrow(), false, Themes.MODERN, layout);
            panels.hoverDrawList().replay(canvas);
        }
        return canvas.toString();
    }

    @Test
    void lockedTiersLeaveTheRankingAndSlotTotalAndShowProgressOnHover() {
        game.kernel().settings().set(Setting.toggle("items.recipe_book.enabled", true), false);
        game.kernel().features().refresh();
        game.ticks(2); // SharedReading hands over on the following tick.
        game.prices().bazaar("COAL", 1, 1).bazaar("WOOD_PICKAXE", 1, 1);
        game.kernel().settings().set(ROWS, 1L);
        var head = icon(4, "Crafted Minions", "Crafted minions: 4/798");
        var coal = icon(7, "Coal Minion", "✖ Tier I");
        var snow = icon(8, "Snow Minion", "✔ Tier I", "✖ Tier II");
        String title = "(1/1) Crafted Minions";
        var menu = open(title, head, coal, snow);
        assertTrue(draw(menu, 7).contains("Check Coal I"), draw(menu, 7));
        assertTrue(draw(menu, -1).contains("Coal Minion I"), draw(menu, -1));
        open("Mining Collections", icon(10, "Coal", "Progress to Coal I: 50%", "25/50"));
        menu = open(title, head, coal, snow);
        var panel = draw(menu, -1);
        assertTrue(panel.contains("Snow Minion II") && panel.contains("1 recipe locked"), panel);
        assertEquals(320, values.get(SLOT_COST).orElseThrow());
        assertTrue(draw(menu, 7).contains("25 of 50"), draw(menu, 7));
        assertTrue(game.services().menuPanels().update(new MenuContents(Optional.of(menu), List.of()),
                Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()), 120).width() <= 120);
        CraftUnlockTest.mining(game, "Coal I");
        menu = open(title, head, coal, snow);
        assertFalse(draw(menu, -1).contains("locked"));
        assertTrue(values.get(SLOT_COST).orElseThrow() < 320);
        profile(2);
        CraftUnlockTest.mining(game);
        menu = open(title, head, coal);
        assertTrue(values.get(SLOT_COST).isEmpty());
        assertTrue(draw(menu, 7).contains("0 of 50"));
        menu = open(title, head, icon(7, "Coal Minion", "✖ Tier I", "✔ Tier II"));
        assertTrue(draw(menu, -1).contains("Coal Minion I"));
    }

    @Test
    void aBoughtMinionOpensNothingAndAnOpenPageDoes() {
        CraftUnlockTest.mining(game);
        CraftUnlockTest.carry(game, "COAL_GENERATOR_5");
        var coal = icon(7, "Coal Minion", "✖ Tier I");
        String title = "(1/1) Crafted Minions";
        assertTrue(draw(open(title, coal), 7).contains("locked"));
        CraftUnlockTest.page(game, "COAL_GENERATOR_1", false);
        game.accept(new Facts.MenuClosed(1));
        assertFalse(draw(open(title, coal), 7).contains("locked"));
    }

    @Test
    void slayerLevelChangesWhileThePanelIsOpen() {
        var menu = open("(1/1) Crafted Minions", icon(7, "Sven Minion", "✖ Tier I"));
        assertTrue(draw(menu, 7).contains("Check Wolf Slayer 4"), draw(menu, 7));
        CraftUnlockTest.wolf(game, 3);
        assertTrue(draw(menu, -1).contains("1 recipe locked"));
        assertTrue(draw(menu, 7).contains("You have 3"));
        CraftUnlockTest.wolf(game, 4);
        assertFalse(draw(menu, -1).contains("locked"));
        assertFalse(draw(menu, 7).contains("Wolf Slayer"));
    }

    @Test
    void theMenusOwnTotalCountsFromTheFirstPage() {
        var menu = open("(1/3) Crafted Minions", icon(4, "Crafted Minions", "Crafted minions: 668/798"),
                icon(7, "Snow Minion", "✔ Tier I", "✖ Tier II"));
        assertEquals(668, values.get(UNIQUE).orElseThrow());
        assertEquals(32, values.get(TO_SLOT).orElseThrow());
        var panel = draw(menu, -1);
        assertTrue(panel.contains("668") && !panel.contains("668+"), panel);
    }

    @Test
    void advicePersistsAndLabelsStayInTheMenu() {
        game.kernel().settings().set(PANEL, true);
        var own = open("Snow Minion I", icon(1, "Info", "Time Between Actions: 14s", "Max Storage: 64"),
                icon(30, "Upgrade", "Time Between Actions: 12s", "Max Storage: 128", "You need 64 more Snow Block."));
        var panel = draw(own, -1);
        assertTrue(panel.contains("640") && panel.contains("+16.7%") && panel.contains("128"), panel);
        assertEquals(640, values.get(COST).orElseThrow());
        assertFalse(values.get(READY).orElseThrow());
        game.kernel().settings().set(PRICE, "buy_order");
        assertEquals(512, values.get(COST).orElseThrow());
        game.kernel().settings().set(PANEL, false);
        assertFalse(draw(own, -1).contains("Next tier"));
        game.accept(new Facts.MenuClosed(1));
        assertTrue(values.get(COST).isEmpty());
        assertTrue(values.get(READY).isEmpty());
        now += 3 * 86400000L;
        var menu = open("(1/3) Crafted Minions", icon(7, "Snow Minion", "✔ Tier I", "✖ Tier II"),
                icon(9, "Clay Minion", "✔ Tier I"), icon(10, "Back"));
        assertEquals(2, values.get(UNIQUE).orElseThrow());
        assertEquals(3, values.get(TO_SLOT).orElseThrow());
        panel = draw(menu, -1);
        // The recipe prices tier II: 32 snow blocks. No menu of it had to be opened first.
        assertTrue(panel.contains("256") && panel.contains("2+") && panel.contains("Snow Minion II"), panel);
        assertTrue(values.get(SLOT_COST).isEmpty());
        var hover = draw(menu, 7);
        assertTrue(hover.contains("Snow Block") && hover.contains("×32") && hover.contains("256"), hover);
        game.prices().bazaar("SNOW_BLOCK", 12, 11);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        assertTrue(draw(menu, -1).contains("352"));
        var overlays = game.services().slotOverlays();
        var snow = menu.item(7).orElseThrow();
        assertEquals(Optional.of(SlotDecoration.text("II", SlotText.WHITE)), overlays.menuSlotDecoration(snow, menu));
        assertEquals(Optional.of(SlotDecoration.text("✔", SlotText.GREEN)),
                overlays.menuSlotDecoration(menu.item(9).orElseThrow(), menu));
        assertTrue(overlays.menuSlotDecoration(menu.item(10).orElseThrow(), menu).isEmpty());
        var item = SlotLabelsTest.item("{\"id\":\"SNOW_GENERATOR_4\"}", "Snow Minion IV");
        assertEquals(Optional.of(SlotDecoration.text("IV", SlotText.WHITE)), overlays.decoration(item, Optional.of(menu)));
        game.kernel().settings().set(CRAFTED_LABELS, false);
        assertTrue(overlays.menuSlotDecoration(snow, menu).isEmpty());
        game.kernel().settings().reset(CRAFTED_LABELS);
        assertTrue(overlays.menuSlotDecoration(snow, menu).isPresent());
        game.accept(new Facts.MenuClosed(1));
        enabled(false);
        assertTrue(values.get(UNIQUE).isEmpty());
        assertFalse(game.hud().widgets().contains(ID));
        enabled(true);
        assertEquals(2, values.get(UNIQUE).orElseThrow());
        menu = open("(2/3) Crafted Minions", icon(8, "Coal Minion", "✖ Tier I"));
        assertTrue(draw(menu, -1).contains("352"));
        profile(2);
        assertTrue(values.get(UNIQUE).isEmpty());
        assertFalse(draw(menu, -1).contains("Snow Minion II"));
        profile(1);
        assertEquals(2, values.get(UNIQUE).orElseThrow());
    }

    @Test
    void unknownMaterialStaysUnpricedAndLateProfileIdKeepsReadings() {
        game.kernel().settings().set(PANEL, true);
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Pear"), false));
        var own = open("Snow Minion I", icon(3, "Upgrade", "You need 32 more Unlisted Material."));
        assertTrue(values.get(COST).isEmpty());
        assertFalse(values.get(READY).orElseThrow());
        assertFalse(draw(own, -1).contains("Cost now"));
        var page = open("(1/3) Crafted Minions", icon(7, "Snow Minion", "✔ Tier I", "✖ Tier II"));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000003"), false));
        assertTrue(draw(page, -1).contains("320"));
        game.accept(new Facts.MenuClosed(1));
        enabled(false);
        enabled(true);
        assertEquals(1, values.get(UNIQUE).orElseThrow());
        page = open("(2/3) Crafted Minions", icon(7, "Iron Minion", "✖ Tier I"));
        assertTrue(draw(page, -1).contains("Snow Minion II"));
        profile(1);
        assertTrue(values.get(UNIQUE).isEmpty());
    }

    @Test
    void sacksLowerTheCostAndTheOpenMinionShowsThem() {
        game.kernel().settings().set(PANEL, true);
        sacks(20);
        var menu = open("(1/3) Crafted Minions", icon(7, "Snow Minion", "✔ Tier I", "✖ Tier II"));
        assertTrue(draw(menu, -1).contains("120"), draw(menu, -1));
        assertTrue(draw(menu, 7).contains("Have"));
        game.kernel().settings().set(SACKS, false);
        assertTrue(draw(menu, -1).contains("320"));
        game.kernel().settings().reset(SACKS);
        game.accept(new Facts.MenuClosed(1));
        sacks(32);
        menu = open("(1/3) Crafted Minions", icon(7, "Snow Minion", "✔ Tier I", "✖ Tier II"));
        assertTrue(draw(menu, -1).contains("Ready"));
        game.accept(new Facts.MenuClosed(1));
        var own = open("Snow Minion I", icon(3, "Upgrade", "You need 64 more Snow Block."));
        assertEquals(320, values.get(COST).orElseThrow());
        assertTrue(draw(own, -1).contains("In sacks"));
        // Without the menu's own line the recipe still says what tier II takes.
        game.accept(new Facts.MenuClosed(1));
        own = open("Snow Minion I", icon(3, "Info", "Time Between Actions: 13s"));
        assertTrue(draw(own, -1).contains("×32"), draw(own, -1));
    }

    private void sacks(long blocks) {
        open("Mining Sack", new SlotItem(11, "minecraft:snow_block", "SNOW_BLOCK", 1, GameText.of("Snow Block"),
                List.of(GameText.of("Stored: " + blocks + "/20.1k"))));
        game.accept(new Facts.MenuClosed(1));
    }

    @Test
    void readyFiresOnceAndExchangeIsExcluded() {
        game.kernel().settings().set(PANEL, true);
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("items.minion_ready"), events::add);
        var next = icon(42, "Next tier", "Max Storage: 128");
        open("Snow Minion I", next);
        assertTrue(values.get(READY).orElseThrow());
        assertEquals(0, values.get(COST).orElseThrow());
        game.accept(new Facts.MenuClosed(1));
        open("Snow Minion I", next);
        var exchange = open("Snow Minion XI", next);
        assertTrue(draw(exchange, -1).contains("NPC exchange"));
        assertTrue(values.get(READY).isEmpty());
        assertEquals(List.of(Map.of("minion", "Snow Minion", "tier", 2L)), events);
    }

    private void tab(String status) {
        game.accept(new Facts.TabList(GameText.of(""), GameText.of(""), List.of(GameText.of("Guests (1)"),
                GameText.of("Minions: 20/25"), GameText.of(" 2x Snow Minion XI [" + status + "]"))));
    }

    private boolean live() {
        game.hud().frame(new TextCanvas(200, 100), new HudSpace(1200, 900, 1, 1), Map.of(), null);
        return game.hud().live(ID);
    }

    /** On the own island the tab list comes back before the profile id. */
    private void comeHome(int n, String status) {
        game.accept(new Facts.Connection(true));
        location("dynamic");
        tab(status);
        profile(n);
    }

    @Test
    void comingHomeDoesNotReportTheSameMinionsAgain() {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("items.minion_status"), events::add);
        comeHome(1, "BLOCKED");
        assertEquals(1, events.size());
        comeHome(1, "BLOCKED");
        assertEquals(1, events.size());
        assertEquals(2, values.get(ATTENTION).orElseThrow());
        tab("ACTIVE");
        now += 31000;
        comeHome(1, "BLOCKED");
        assertEquals(2, events.size());
        comeHome(2, "BLOCKED");
        assertEquals(3, events.size());
    }

    @Test
    void alertsRequireAQuietIntervalOnTheIsland() {
        location("dynamic");
        assertFalse(live());
        game.hud().setExpanded(true);
        assertTrue(live());
        game.hud().setExpanded(false);
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("items.minion_status"), events::add);
        tab("BLOCKED");
        assertEquals(20, values.get(PLACED).orElseThrow());
        assertEquals(25, values.get(SLOTS).orElseThrow());
        assertEquals(2, values.get(ATTENTION).orElseThrow());
        assertTrue(live());
        assertTrue(values.get(Id.of("sbu.alert.line")).isEmpty());
        game.kernel().settings().set(HUD, false);
        assertFalse(live());
        game.kernel().settings().set(HUD, true);
        assertTrue(live());
        game.kernel().settings().set(STATUS_ALERT, true);
        game.kernel().settings().set(SOUND, true);
        tab("FULL");
        tab("ACTIVE");
        now += 29000;
        tab("BLOCKED");
        assertEquals(1, events.size());
        tab("ACTIVE");
        now += 30000;
        tab("BLOCKED");
        assertEquals(2, events.size());
        assertEquals(Map.of("tier", 11L, "minion", "Snow Minion", "status", "BLOCKED"), events.getLast());
        assertEquals("Snow Minion XI · Blocked", values.get(Id.of("sbu.alert.line")).orElseThrow());
        assertEquals(1, game.alerts().stream().filter("sound WARNING"::equals).count());
        game.kernel().settings().set(OK, "active, blocked");
        assertEquals(0, values.get(ATTENTION).orElseThrow());
        location("hub");
        tab("FULL");
        assertFalse(live());
        assertTrue(values.get(PLACED).isEmpty());
        assertTrue(values.get(SLOTS).isEmpty());
        assertTrue(values.get(ATTENTION).isEmpty());
        assertEquals(2, events.size());
    }

    @Test
    void aVisitedIslandsMinionsAreNotYours() {
        location("dynamic");
        game.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK GUEST"), List.of()));
        game.kernel().settings().set(MARK_OPENED, true);
        click(1);
        visit();
        assertTrue(marks().isEmpty());
        assertTrue(values.get(OPENED).isEmpty());
    }
}
