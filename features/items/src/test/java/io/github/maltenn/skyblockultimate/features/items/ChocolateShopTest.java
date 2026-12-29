package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.domain.menu.GuardMenus;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.ChocolateShop.*;
import static io.github.maltenn.skyblockultimate.features.items.ChocolateReadTest.icon;
import static io.github.maltenn.skyblockultimate.features.items.ShopTradeTest.trade;

class ChocolateShopTest {
    @TempDir Path folder;
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Settings settings;
    private Values values;
    private final List<Map<String, Object>> reads = new ArrayList<>();
    private final List<Map<String, Object>> stops = new ArrayList<>();
    private final List<Map<String, Object>> confirmations = new ArrayList<>();
    private final SkyblockItem bar = trade("BAR", "Hot-Chocolate Mixin", "1,000,000 Chocolate");
    private final SkyblockItem loss = trade("BAR", "Rabbit's Foot", "3,000,000 Chocolate", "1,204,200 Coins");
    private final SkyblockItem cheap = trade("B", "Candy", "1,000,000 Chocolate");

    @BeforeEach
    void start() {
        var module = new GeneratedModule().modules().iterator().next();
        var shops = module.features().stream().filter(f -> List.of("items.chocolate_shop", "items.npc_shop")
                .contains(f.id().value())).toList();
        game = ReplayHarness.withServices(folder, () -> now, new ModuleDescriptor(module.id(), module.dependsOn(), shops));
        settings = game.kernel().settings();
        assertFalse(settings.get(YEARLY), "off until the player asks");
        settings.set(YEARLY, true);
        values = game.session().values();
        game.prices().npc("BAR", 4200).npc("B", 756);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listen(Id.of("items.chocolate_shop_read"), reads::add);
        game.services().triggers().listen(Id.of("items.chocolate_guard_stopped"), stops::add);
        game.services().triggers().listen(Id.of("items.chocolate_guard_confirmed"), confirmations::add);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), () -> game.errors().toString());
    }

    private MenuContents menu(String title, SkyblockItem... items) {
        var slots = new ArrayList<MenuItem>();
        for (var i : items)
            slots.add(new MenuItem(10 + slots.size(), "paper", Optional.of(i.id()), i.count(), i.name(), i.lore()));
        String type = title.equals("Chocolate Factory") ? "chocolate_factory" : Menu.UNKNOWN;
        return new MenuContents(Optional.of(new Menu(type, title, Optional.empty(), 54, slots)), List.of(items));
    }

    private String panel(MenuContents contents) {
        var panels = game.services().menuPanels();
        for (int i = 0; i < 20; i++) panels.tick();
        panels.update(contents, Themes.MODERN, new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(240, 100);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    private void factory() {
        panel(menu("Chocolate Factory", icon("5,000,000 Chocolate", "100 per second")));
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void profile(int id) {
        chat("You are playing on profile: " + (id == 1 ? "Apple" : "Banana"));
        chat("Profile ID: 00000000-0000-0000-0000-00000000000" + id);
    }

    private List<String> lines(SkyblockItem item) {
        return game.services().tooltips().lines(item, false).stream().map(TooltipLine::text).toList();
    }

    private Optional<SlotDecoration> mark(MenuContents contents, int index) {
        var m = contents.menu().orElseThrow();
        return game.services().slotOverlays().menuSlotDecoration(m.items().get(index), m);
    }

    @Test
    void shopAndReceipts() {
        factory();
        assertEquals(5000000L, values.get(BALANCE).orElseThrow());
        assertEquals(100.0, values.get(PRODUCTION).orElseThrow());
        var shop = menu("Chocolate Shop", cheap, bar, icon("Milestone", "Chocolate Spent: 1,500"));
        String text = panel(shop);
        assertTrue(text.contains("Chocolate Shop") && text.contains("Balance worth") && text.contains("up to ") && text.contains("buys 5"), text);
        assertEquals(SlotDecoration.text("4.2k", SlotText.GREEN), mark(shop, 1).orElseThrow());
        assertEquals(bar.name(), values.get(BEST).orElseThrow());
        assertEquals(4200, values.get(RATE).orElseThrow(), 0.001);
        assertEquals(21000, values.get(WORTH).orElseThrow(), 0.001);
        assertEquals(1500, values.get(SPENT).orElseThrow());
        assertEquals(2, values.get(AFFORDABLE).orElseThrow());
        assertEquals("shop", values.get(OPEN).orElseThrow());
        chat("You bought Hot-Chocolate Mixin x2!");
        assertEquals(3000000, values.get(BALANCE).orElseThrow());
        settings.set(ESTIMATE_MINUTES, 1L);
        now = now.plusSeconds(30);
        assertTrue(panel(shop).contains("~"));
        assertEquals(3003000, values.get(BALANCE).orElseThrow());
        now = now.plusSeconds(100);
        assertTrue(panel(shop).contains("ago"));
        assertEquals(3006000, values.get(BALANCE).orElseThrow());
        assertEquals(1, reads.size());
        game.kernel().events().post(new MenuChanged(Optional.empty(), shop.menu()));
        assertTrue(values.get(OPEN).isEmpty());
        assertTrue(values.get(AFFORDABLE).isEmpty());
        assertTrue(values.get(RATE).isPresent());
        now = now.plusSeconds(5);
        chat("You bought Candy!");
        now = now.plusSeconds(1);
        chat("You bought Candy!");
        assertEquals(2006000, values.get(BALANCE).orElseThrow());
        game.prices().npc("BAR", 10);
        game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.NPC));
        assertEquals("Candy", values.get(BEST).orElseThrow());
        factory();
        assertEquals(5000000, values.get(BALANCE).orElseThrow());
    }

    @Test
    void tooltipAndControls() {
        factory();
        var unknown = trade("MISSING", "Mystery", "1 Chocolate");
        var big = trade("B", "Big", "6,200,000 Chocolate");
        var shop = menu("Chocolate Shop", bar, cheap, loss, unknown, big);
        panel(shop);
        assertEquals(List.of("4.2k coins per million chocolate · best"), lines(bar));
        assertEquals(lines(bar), game.services().tooltips().iconLines(bar.lore(), false).stream()
                .map(TooltipLine::text).toList(), "a button without a SkyBlock id");
        assertTrue(lines(cheap).getFirst().endsWith("18% of best"));
        assertTrue(lines(loss).containsAll(List.of("Loses 1.2M coins on resale", "Uses 60% of your chocolate")));
        assertTrue(lines(unknown).contains("No resale value"));
        assertTrue(lines(big).contains("Affordable in 3h 20m"));
        settings.set(WARN_PERCENT, 80L);
        assertFalse(lines(loss).contains("Uses 60% of your chocolate"));
        settings.set(ROWS, 1L);
        assertFalse(panel(shop).contains("Candy"));
        settings.set(PANEL, false);
        assertFalse(panel(shop).contains("Chocolate Shop"));
        assertTrue(mark(shop, 0).isPresent());
        settings.set(SLOT_TEXT, false);
        assertTrue(mark(shop, 0).isEmpty());
        settings.set(TOOLTIP, false);
        assertTrue(lines(loss).isEmpty());
        assertTrue(game.services().tooltips().iconLines(bar.lore(), false).isEmpty());
    }

    @Test
    void guardsAreIndependentAndOptIn() {
        factory();
        panel(menu("Chocolate Shop", bar, loss));
        var guard = game.services().itemGuard();
        assertTrue(guard.check(loss, Action.MENU).isEmpty());
        settings.set(GUARD, true);
        for (var action : Action.values()) if (action != Action.MENU) assertTrue(guard.check(loss, action).isEmpty());
        assertTrue(guard.check(loss, Action.MENU).isPresent());
        assertEquals("loses 1.2M coins", stops.getFirst().get("reason"));
        assertTrue(guard.check(loss, Action.MENU).isEmpty());
        assertEquals(1, confirmations.size());
        settings.set(GUARD, false);
        settings.set(GUARD_PERCENT, 20L);
        assertTrue(guard.check(bar, Action.MENU).isPresent());
        assertEquals("uses 20% of your chocolate", stops.getLast().get("reason"));
        assertEquals(2, values.get(BLOCKED).orElseThrow());
        settings.set(GUARD, true);
        panel(menu("Other", loss));
        assertTrue(guard.check(loss, Action.MENU).isEmpty());
        panel(menu("Chocolate Shop", loss));
        settings.set(Setting.toggle("items.chocolate_shop.enabled", true), false);
        game.kernel().features().refresh();
        for (var key : List.of(BALANCE, PRODUCTION, BEST, RATE, WORTH, SPENT, BLOCKED, OPEN, AFFORDABLE, TO_BUY))
            assertTrue(values.get(key).isEmpty(), key.toString());
        assertTrue(guard.check(loss, Action.MENU).isEmpty());
    }

    @Test
    void plainIconBeforePanelAndAfterClose() {
        settings.set(GUARD, true);
        game.prices().name("BAR", loss.name());
        var icon = GuardMenus.iconItem(new GuardMenus.Icon(loss.name(), loss.lore()), 1);
        game.accept(new Facts.MenuOpened(1, GameText.of("Chocolate Shop"), 54));
        var guard = game.services().itemGuard();
        assertEquals(Optional.of("loses 1.2M coins"), guard.check(icon, Action.MENU));
        game.accept(new Facts.MenuClosed(1));
        now = now.plusSeconds(4);
        assertTrue(guard.check(icon, Action.MENU).isEmpty());
    }

    @Test
    void optionsVisitorAndHoppity() {
        factory();
        settings.set(GUARD, true);
        panel(menu("Chocolate Shop", bar, loss));
        String options = panel(menu("Shop Trading Options", icon("Go Back", "To Chocolate Shop"), loss));
        assertTrue(options.contains("Rabbit's Foot") && !options.contains(bar.name()), options);
        assertEquals("options", values.get(OPEN).orElseThrow());
        assertTrue(game.services().itemGuard().check(loss, Action.MENU).isEmpty());
        chat("You bought Rabbit's Foot!");
        assertEquals(2000000L, values.get(BALANCE).orElseThrow());
        assertTrue(panel(menu("Hoppity", cheap, loss, trade("A", "Gift", "10 Coins"))).contains("To buy"));
        assertEquals(3, values.get(TO_BUY).orElseThrow());
        assertTrue(game.services().itemGuard().check(loss, Action.MENU).isEmpty());
        assertFalse(panel(menu("Hoppity", icon("Accept Offer", "Required: Hay"))).contains("To buy"));
        assertTrue(values.get(TO_BUY).isEmpty());
        assertEquals("Candy", values.get(BEST).orElseThrow());
    }

    @Test
    void profileIsolationAndLateIdentification() {
        factory();
        panel(menu("Chocolate Shop", bar));
        profile(1);
        assertEquals(5000000, values.get(BALANCE).orElseThrow());
        profile(2);
        assertTrue(values.get(BALANCE).isEmpty());
        assertTrue(values.get(BEST).isEmpty());
        panel(menu("Chocolate Factory", icon("100 Chocolate")));
        panel(menu("Chocolate Shop", cheap));
        profile(1);
        assertEquals(bar.name(), values.get(BEST).orElseThrow());
        assertEquals(5000000, values.get(BALANCE).orElseThrow());
        profile(2);
        assertEquals(100, values.get(BALANCE).orElseThrow());
        assertEquals("Candy", values.get(BEST).orElseThrow());
    }

    @Test
    void resaleStepsAsideOnlyForChocolate() {
        settings.set(SLOT_TEXT, false);
        settings.set(PANEL, false);
        var coins = trade("B", "Coin trade", "10 Coins");
        var mixed = menu("Chocolate Shop", bar, coins);
        String text = panel(mixed);
        assertTrue(text.contains("Resale") && text.contains("Coin trade") && !text.contains(bar.name()), text);
        assertTrue(mark(mixed, 0).isEmpty());
        assertTrue(mark(mixed, 1).isPresent());
        assertFalse(lines(bar).stream().anyMatch(s -> s.startsWith("Resale") || s.startsWith("Per Chocolate")));
        assertTrue(lines(coins).stream().anyMatch(s -> s.startsWith("Resale")));
    }

    @Test
    void rowsExplainTheirRateAndPointAtTheirSlot() {
        factory();
        panel(menu("Chocolate Shop", cheap, bar, loss));
        var panels = game.services().menuPanels();
        var layout = new ElementLayout(new FixedWidthMeasurer());
        var found = new LinkedHashMap<List<Integer>, String>();
        for (float y = 0; y < 100; y += 2) panels.partAt(20, y).ifPresent(part -> {
            panels.card(part, false, Themes.MODERN, layout);
            var canvas = new TextCanvas(240, 120);
            panels.hoverDrawList().replay(canvas);
            found.put(part.slots(), canvas.toString());
        });
        assertEquals(List.of(List.of(11), List.of(10), List.of(12)), List.copyOf(found.keySet()));
        assertTrue(found.get(List.of(11)).contains("Enough for") && found.get(List.of(11)).contains("Gain"),
                found.toString());
        // The shop has a limited stock a year, so nobody can sell as many as the chocolate would pay for.
        assertFalse(found.get(List.of(11)).contains("All of them"), found.toString());
        assertTrue(found.get(List.of(12)).contains("Loss"), found.toString());
    }

    @Test
    void hoppitysShopIsRemindedOnceAYear() {
        var shown = new ArrayList<String>();
        values.observe(Id.of("sbu.alert.line"), v -> v.ifPresent(text -> shown.add(text.toString())));
        now = SkyblockCalendar.startOf(400, new SkyblockDate(SkyblockDate.Season.EARLY_SPRING, 3));
        profile(1);
        game.ticks(100);
        assertTrue(shown.isEmpty(), "never shopped there");
        game.accept(new Facts.MenuOpened(1, GameText.of("Hoppity"), 54));
        panel(menu("Hoppity", cheap));
        game.accept(new Facts.MenuClosed(1));
        game.ticks(100);
        assertTrue(shown.isEmpty(), "seen this year");
        now = SkyblockCalendar.startOf(401, new SkyblockDate(SkyblockDate.Season.WINTER, 3));
        game.ticks(100);
        assertTrue(shown.isEmpty(), "no hunt");
        now = SkyblockCalendar.startOf(402, new SkyblockDate(SkyblockDate.Season.EARLY_SPRING, 1));
        game.ticks(300);
        assertEquals(1, shown.size());
    }
}
