package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.ChocolateFactory.*;
import static io.github.maltenn.skyblockultimate.features.items.FactoryRankTest.*;

class ChocolateFactoryTest {
    @TempDir Path folder;
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Values values;
    private Menu current;
    private final List<String> lines = new ArrayList<>();
    private final List<Map<String, Object>> events = new ArrayList<>();

    @BeforeEach void start() {
        var module = new GeneratedModule().modules().iterator().next();
        var features = module.features().stream().filter(f -> f.id().value().equals("items.chocolate_factory")).toList();
        game = ReplayHarness.withServices(folder, () -> now, new ModuleDescriptor(module.id(), module.dependsOn(), features));
        values = game.session().values();
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
        values.observe(Id.of("sbu.alert.line"), v -> v.ifPresent(text -> lines.add(text.toString())));
        for (String name : List.of("upgrade_affordable", "upgrade_bought", "prestige_ready"))
            game.services().triggers().listen(Id.of("items.chocolate_" + name), events::add);
    }

    @AfterEach void healthy() {
        assertTrue(game.errors().isEmpty(), () -> game.errors().toString());
    }

    private void profile(int n) {
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: " + (n == 1 ? "Apple" : "Banana")), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-00000000000" + n), false));
    }

    private void show(Menu next) {
        game.kernel().events().post(new MenuChanged(Optional.ofNullable(next), Optional.ofNullable(current)));
        current = next;
    }

    private Menu factory(int level, int balance) {
        return menu(production(), bro(level, 1200), item(9, balance + " Chocolate", "400 per second"));
    }

    private void advance(int seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    private String panel(Menu m) {
        var panels = game.services().menuPanels();
        for (int i = 0; i < 20; i++) panels.tick();
        panels.update(new MenuContents(Optional.of(m), List.of()), Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer()));
        var canvas = new TextCanvas(360, 160);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    private Optional<SlotDecoration> mark(Menu m, MenuItem item) {
        return game.services().slotOverlays().menuSlotDecoration(item, m);
    }

    @Test void panelMarksAndTooltip() {
        var m = factory(14, 1500);
        show(m);
        assertTrue(panel(m).contains("Best upgrades"));
        var employee = m.items().get(1);
        assertEquals("#1", mark(m, employee).orElseThrow().text().orElseThrow());
        var icon = ChocolateReadTest.icon(employee.name(), employee.lore().toArray(String[]::new));
        var tips = game.services().tooltips().lines(icon, true).stream().map(TooltipLine::text).toList();
        assertTrue(tips.contains("Best upgrade"), tips.toString());
        assertTrue(tips.contains("Multiplier 4x · base 100/s"));
        assertTrue(tips.getFirst().contains("pays back"));
        assertEquals(tips, game.services().tooltips().iconLines(employee.lore(), true).stream()
                .map(TooltipLine::text).toList(), "a button without a SkyBlock id");
        assertTrue(values.get(CARD).isPresent());
        var other = new Menu(Menu.UNKNOWN, "Elsewhere", Optional.empty(), 54, m.items());
        show(other);
        assertFalse(panel(other).contains("Best upgrades"));
        assertTrue(mark(other, employee).isEmpty());
        assertTrue(game.services().tooltips().lines(icon, true).isEmpty());
        assertTrue(game.services().tooltips().iconLines(employee.lore(), true).isEmpty());
    }

    @Test void recordedMaxedFactoryIsQuiet() {
        var m = FactoryReadTest.live(game);
        assertFalse(panel(m).contains("Best upgrades"));
        assertTrue(m.items().stream().allMatch(i -> mark(m, i).isEmpty()));
        assertTrue(values.get(CARD).isEmpty());
        assertEquals(4.424, values.get(MULTIPLIER).orElseThrow());
        assertTrue(lines.isEmpty() && events.isEmpty());
    }

    @Test void profileReloadAndBaseline() {
        profile(1);
        show(factory(14, 1500));
        show(null);
        assertEquals("Rabbit Bro 15", values.get(BUY_NOW).orElseThrow());
        profile(2);
        assertTrue(values.get(BEST).isEmpty());
        profile(1);
        assertEquals("Rabbit Bro 15", values.get(BEST).orElseThrow());
        game.accept(new Facts.Location("mini2A", "SKYBLOCK", null, "garden", null));
        show(factory(14, 1500));
        show(null);
        advance(4);
        assertTrue(events.isEmpty() && lines.isEmpty());
    }

    @Test void restoredWalletCanCrossAfterItsSilentBaseline() {
        game.kernel().settings().set(NOTIFY, true);
        profile(1);
        show(factory(14, 400));
        show(null);
        profile(2);
        profile(1);
        assertTrue(events.isEmpty());
        advance(3);
        assertEquals(1, events.size());
        assertEquals(1, lines.size());
    }

    @Test void crossingAndExpiry() {
        game.kernel().settings().set(NOTIFY, true);
        show(factory(14, 400));
        assertEquals(2L, values.get(BEST_IN).orElseThrow());
        show(null);
        advance(1);
        assertTrue(events.isEmpty());
        advance(1);
        advance(10);
        assertEquals(1, events.size());
        assertEquals(1, lines.size());
        assertEquals("Rabbit Bro 15", events.getFirst().get("upgrade"));
        advance(3601);
        assertTrue(values.get(BUY_NOW).isEmpty() && values.get(BEST_IN).isEmpty());
        assertTrue(values.get(AFFORDABLE).isEmpty() && values.get(CARD).isEmpty());
        assertEquals(1, events.size());
    }

    @Test void boughtAndPrestige() {
        show(factory(14, 400));
        show(factory(16, 0));
        assertEquals(16L, events.getFirst().get("level"));
        assertEquals(1200L, events.getFirst().get("cost"));
        var ready = item(4, "Chocolate Factory III", "Click to prestige!");
        show(menu(production(), bro(16, 1200), item(8, "400 Chocolate"), ready));
        show(menu(production(), bro(16, 1200), item(8, "401 Chocolate"), ready));
        assertEquals(2, events.size());
        assertEquals(3L, events.getLast().get("level"));
    }

    @Test void firstReadingCoversAllAlreadyAffordableChoices() {
        var coach = item(8, "Coach Jackrabbit", "Cost", "600 Chocolate");
        show(menu(production(), bro(1, 200), coach, item(9, "800 Chocolate", "400 per second")));
        show(menu(production(), bro(1, 4000), coach, item(9, "800 Chocolate", "400 per second")));
        show(null);
        advance(1);
        assertTrue(events.isEmpty() && lines.isEmpty());
    }

    @Test void marksSaveTargetAndBestAffordableTogether() {
        var m = menu(production(), bro(1, 1200), item(8, "Coach Jackrabbit", "Cost", "600 Chocolate"),
                item(9, "800 Chocolate", "400 per second"));
        show(m);
        assertEquals(SlotText.GOLD, mark(m, m.items().get(1)).orElseThrow().textRgb());
        assertTrue(mark(m, m.items().get(2)).orElseThrow().highlight().isPresent());
        assertEquals("Coach Jackrabbit I", values.get(BUY_NOW).orElseThrow());
        game.kernel().settings().set(SLOT_MARKS, false);
        assertTrue(m.items().stream().allMatch(i -> mark(m, i).isEmpty()));
        game.kernel().settings().set(PANEL, false);
        assertFalse(panel(m).contains("Best upgrades"));
        game.kernel().settings().set(NOTIFY, false);
        show(null);
        advance(2);
        assertEquals(1, events.size());
        assertTrue(lines.isEmpty());
    }

    @Test void towerFromValues() {
        try (var active = values.publish(ValueKey.of("everyday.time_tower_active", Long.class))) {
            active.set(1L);
            show(menu(production(), bro(14, 1200), item(8, "0 Chocolate", "400 per second"),
                    item(7, "Time Tower I", "by +2x for 1h.")));
            assertEquals(2, values.get(BEST_GAIN).orElseThrow());
            assertEquals(5L, values.get(BEST_IN).orElseThrow());
        }
    }

    private void click(int slot, int button) {
        game.kernel().events().post(new MenuClick(slot, button, 0));
    }

    private boolean goalFramed(Menu m) {
        return mark(m, m.items().get(1)).flatMap(d -> d.outline().stream().boxed().findFirst()).isPresent();
    }

    @Test void clickedUpgradeIsRememberedThroughWarpsAndToldOnce() {
        profile(1);
        var m = factory(14, 400);
        int bro = m.items().get(1).slot();
        show(m);
        assertFalse(goalFramed(m));
        click(bro, 1);
        assertFalse(goalFramed(m), "a right click chooses nothing");
        click(bro, 0);
        assertTrue(goalFramed(m));
        var icon = ChocolateReadTest.icon(m.items().get(1).name(), m.items().get(1).lore().toArray(String[]::new));
        assertTrue(game.services().tooltips().lines(icon, false).stream().anyMatch(l -> l.text().startsWith("Reminder in")));
        show(null);
        game.warp("mini9", "garden", "Apple", "00000000-0000-0000-0000-000000000001");
        game.ticks(20);
        assertTrue(lines.isEmpty());
        // Far past the time the balance is estimated for.
        now = now.plusSeconds(20_000);
        game.ticks(20);
        assertEquals(1, lines.size(), lines.toString());
        assertTrue(lines.getFirst().contains("Rabbit Bro 15"));
        game.warp("mini8", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        game.ticks(40);
        assertEquals(1, lines.size());
    }

    private Menu richFactory(String balance, String total) {
        return menu(production(), bro(14, 1200),
                item(13, balance + " Chocolate", "400 per second", "All-time Chocolate: " + total));
    }

    /** As the server sends it: the click asks which menu is open. */
    private Menu open(String title, MenuItem icon) {
        game.accept(new Facts.MenuOpened(7, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(7, List.of(new SlotItem(icon.slot(), "minecraft:paper", null, 1,
                GameText.of(icon.name()), icon.lore().stream().map(GameText::of).toList()))));
        return game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
    }

    private void closeMenu() {
        game.accept(new Facts.MenuClosed(7));
    }

    private boolean framed(Menu m) {
        return mark(m, m.items().getFirst()).flatMap(d -> d.outline().stream().boxed().findFirst()).isPresent();
    }

    @Test void shopItemIsAGoalThroughWarpsAndEndsWithTheLine() {
        profile(1);
        show(richFactory("400", "5,000"));
        show(null);
        var bar = item(20, "Supreme Chocolate Bar", "Cost", "2,000,400 Chocolate", "", "You don't have enough!");
        var shop = open("Chocolate Shop", bar);
        assertFalse(framed(shop));
        click(20, 0);
        assertTrue(framed(shop));
        var tip = game.services().tooltips().menuLines(shop, shop.items().getFirst());
        assertTrue(tip.getFirst().line().text().startsWith("Reminder in"), tip.toString());
        closeMenu();
        game.warp("mini9", "garden", "Apple", "00000000-0000-0000-0000-000000000001");
        now = now.plusSeconds(4_990);
        game.ticks(20);
        assertTrue(lines.isEmpty());
        now = now.plusSeconds(20);
        game.ticks(20);
        assertEquals(List.of("You can buy Supreme Chocolate Bar \u00b7 /cf"), lines);
        now = now.plusSeconds(5_000);
        game.ticks(40);
        assertEquals(1, lines.size());
    }

    @Test void shopGoalEndsWithASecondClickOrThePurchaseAndReplacesTheUpgrade() {
        profile(1);
        var m = factory(14, 400);
        show(m);
        click(m.items().get(1).slot(), 0);
        show(null);
        var bar = item(20, "Supreme Chocolate Bar", "Cost", "2,000,400 Chocolate");
        var shop = open("Chocolate Shop", bar);
        click(20, 0);
        assertTrue(framed(shop));
        show(m);
        assertFalse(goalFramed(m), "one goal at a time");
        show(null);
        click(20, 0);
        assertFalse(framed(shop));
        click(20, 0);
        assertTrue(framed(shop));
        game.accept(new Facts.Chat(GameText.of("You bought Supreme Chocolate Bar!"), false));
        assertFalse(framed(shop));
        now = now.plusSeconds(20_000);
        game.ticks(20);
        assertTrue(lines.isEmpty(), lines.toString());
    }

    @Test void allTimeMilestoneIsAGoalAndSpendingMilestonesAreNot() {
        profile(1);
        show(richFactory("400", "5,000"));
        show(null);
        var spend = open("Chocolate Shop Milestones", item(11, "2nd Shop Milestone", "Spend 2M Chocolate in the Chocolate"));
        click(11, 0);
        assertFalse(framed(spend));
        var made = open("Chocolate Factory Milestones", item(10, "4th Chocolate Milestone", "Reach 9k Chocolate all-time to"));
        click(10, 0);
        assertTrue(framed(made));
        closeMenu();
        // 4,000 more at 400 a second, and the moment kept free for the other feature's line.
        now = now.plusSeconds(11);
        game.ticks(20);
        assertTrue(lines.isEmpty());
        now = now.plusSeconds(4);
        game.ticks(20);
        assertEquals(List.of("Chocolate milestone 9k reached \u00b7 /cf"), lines);
    }

    @Test void goalEndsWithASecondClickAPurchaseOrTheOtherProfile() {
        profile(1);
        var m = factory(14, 400);
        int bro = m.items().get(1).slot();
        show(m);
        click(bro, 0);
        click(bro, 0);
        assertFalse(goalFramed(m));
        click(bro, 0);
        profile(2);
        now = now.plusSeconds(20_000);
        game.ticks(20);
        assertTrue(lines.isEmpty());
        profile(1);
        show(factory(15, 0));
        show(null);
        game.ticks(40);
        assertTrue(lines.isEmpty(), "bought meanwhile");
        var rich = factory(15, 5000);
        show(rich);
        click(bro, 0);
        assertFalse(goalFramed(rich), "affordable already");
    }
}
