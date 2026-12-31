package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Leaves the Garden for the Hub and comes back, the way the game does it: with a new connection. */
class GardenWarpTest {
    private static final String ONE = "00000000-0000-0000-0000-000000000001";
    private static final String TWO = "00000000-0000-0000-0000-000000000002";

    private Instant now = Instant.parse("2026-12-16T12:00:00Z");
    private ReplayHarness game;
    private Values values;
    private final List<String> lines = new ArrayList<>();

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        values.observe(ValueKey.of("sbu.alert.line", String.class), line -> line.ifPresent(lines::add));
        game.warp("mini1", "garden", "Apple", ONE);
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private void hubAndBack(String... tab) {
        game.warp("mini2", "hub", "Apple", ONE);
        wait(30);
        arrive("mini3");
        if (tab.length > 0) tab(tab);
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Apple"), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: " + ONE), false));
        if (tab.length > 0) tab(tab);
        game.ticks(20);
    }

    /** The new connection and place only: the tab list may come before the profile lines. */
    private void arrive(String server) {
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location(server, "SKYBLOCK", null, "garden", null));
    }

    private void wait(int seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    private void tab(String... rows) {
        var all = new ArrayList<>(List.of("               Info", "Area: Garden", " Server: mini1"));
        all.addAll(Arrays.asList(rows));
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, all.stream().map(GameText::of).toList()));
    }

    private void chat(String text) { game.accept(new Facts.Chat(GameText.of(text), false)); }

    private List<Map<String, Object>> listen(String id) {
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of(id), events::add);
        return events;
    }

    private void visitor(String need, String reward) {
        game.accept(new Facts.MenuOpened(1, GameText.of("Sam"), 54));
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(29, "minecraft:clay", null, 1,
                GameText.of("Accept Offer"), List.of("Items Required:", need, "Rewards:", "+20 Copper", reward)
                        .stream().map(GameText::of).toList()))));
    }

    private void inventory(int count) {
        var item = new SkyblockItem("HAY", Optional.empty(), "Hay", List.of(), count, Optional.empty(), "",
                false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
        game.kernel().events().post(new InventorySnapshot(Map.of(0, item)));
    }

    @Test void shoppingListComesAlongToTheHub() {
        game.prices().name("HAY", "Enchanted Hay Bale").bazaar("HAY", 10, 6);
        var covered = listen("garden.visitor_covered");
        tab("Visitors: (1)", " Sam", " Next Visitor: 5m");
        inventory(1);
        visitor("Enchanted Hay Bale x28", "+1 Bits");
        assertEquals("Enchanted Hay Bale x27", values.get(VisitorStock.TEXT).orElseThrow());
        game.warp("mini2", "hub", "Apple", ONE);
        assertEquals("Enchanted Hay Bale x27", values.get(VisitorStock.TEXT).orElseThrow());
        assertTrue(values.get(VisitorStock.CARD).isPresent());
        inventory(1);
        inventory(28);
        assertEquals(1, covered.size());
        game.warp("mini3", "garden", "Apple", ONE);
        tab("Visitors: (1)", " Sam", " Next Visitor: 5m");
        wait(30);
        inventory(28);
        assertEquals(1, covered.size(), "covered was already said in the Hub");
        game.warp("mini4", "garden", "Pear", TWO);
        assertTrue(values.get(VisitorStock.TEXT).isEmpty());
    }

    @Test void firstSackReadingAfterTheWarpIsNoNews() {
        game.prices().name("HAY", "Enchanted Hay Bale").bazaar("HAY", 10, 6);
        var covered = listen("garden.visitor_covered");
        var hay = new SackStock(List.of(new SackStock.Entry("Enchanted Hay Bale", Optional.of("HAY"), 30, true,
                now.toEpochMilli())));
        var sacks = values.publish(SackStock.STOCK);
        tab("Visitors: (1)", " Sam", " Next Visitor: 5m");
        sacks.set(hay);
        inventory(1);
        visitor("Enchanted Hay Bale x28", "+1 Bits");
        sacks.clear();
        game.warp("mini2", "hub", "Apple", ONE);
        inventory(1);
        sacks.set(hay);
        assertEquals(List.of(), covered);
        sacks.close();
    }

    @Test void turningTheListOffForgetsIt() {
        tab("Visitors: (1)", " Sam", " Next Visitor: 5m");
        visitor("Enchanted Hay Bale x28", "+1 Bits");
        game.accept(new Facts.MenuClosed(1));
        assertTrue(values.get(VisitorStock.TEXT).isPresent());
        var enabled = Setting.toggle("garden.visitor_stock.enabled", true);
        game.kernel().settings().set(enabled, false);
        game.kernel().features().refresh();
        game.kernel().settings().set(enabled, true);
        game.kernel().features().refresh();
        assertTrue(values.get(VisitorStock.TEXT).isEmpty());
    }

    @Test void rareRewardIsAnnouncedOnceWhileTheVisitorWaits() {
        var rare = listen("garden.visitor_rare_found");
        tab("Visitors: (1)", " Sam", " Next Visitor: 5m");
        visitor("Enchanted Hay Bale x28", "Space Helmet");
        assertEquals(1, rare.size());
        hubAndBack("Visitors: (1)", " Sam", " Next Visitor: 4m");
        visitor("Enchanted Hay Bale x28", "Space Helmet");
        assertEquals(1, rare.size());
        hubAndBack("Visitors: (1)", " Spaceman", " Next Visitor: 4m");
        hubAndBack("Visitors: (1)", " Sam", " Next Visitor: 4m");
        visitor("Enchanted Hay Bale x28", "Space Helmet");
        assertEquals(2, rare.size(), "a new visit");
    }

    @Test void contestWarningComesOncePerContest() {
        var soon = listen("garden.contest_soon");
        tab("Jacob's Contest:", " Starts in: 2m", " ○ Mushroom");
        assertEquals(1, soon.size());
        hubAndBack("Jacob's Contest:", " Starts in: 1m", " ○ Mushroom");
        assertEquals(1, soon.size());
        wait(3600);
        tab("Jacob's Contest:", " Starts in: 2m", " ○ Wheat");
        assertEquals(2, soon.size());
    }

    @Test void trapAlertsAreNotRepeated() {
        tab("Pest Traps: 1/3", " Full Traps: #1", " No Bait: #2");
        int first = game.alerts().size();
        assertTrue(game.alerts().stream().anyMatch(a -> a.contains("Pest trap full: #1")), game.alerts().toString());
        hubAndBack("Pest Traps: 1/3", " Full Traps: #1", " No Bait: #2");
        assertEquals(first, game.alerts().size(), game.alerts().toString());
        hubAndBack("Pest Traps: 2/3", " Full Traps: #1, #2", " No Bait: #2");
        assertTrue(game.alerts().getLast().equals("sound PING"), game.alerts().toString());
    }

    @Test void vacuumReadyComesOnceUntilItIsUsed() {
        game.kernel().settings().set(VacuumTracker.GOAL, 10L);
        var ready = listen("garden.vacuum_ready");
        for (int visit = 0; visit < 3; visit++) {
            tab("Pests:", " Alive: 0", " Bonus: INACTIVE");
            game.kernel().events().post(new InventorySnapshot(Map.of(9, VacuumReadTest.bag("b", 20))));
            wait(6);
            assertEquals(1, ready.size(), "visit " + visit);
            hubAndBack();
        }
    }

    @Test void feverSessionGoesOnWithoutTheTimeAway() {
        game.kernel().settings().set(CropFever.ALWAYS, true);
        chat(FarmEventPatterns.START.examples().getFirst());
        wait(10);
        chat(FarmEventPatterns.END.examples().getFirst());
        chat(FarmEventPatterns.DROP.examples().getFirst());
        String drops = values.get(CropFever.DROPS).orElseThrow();
        String panel = String.valueOf((Object) values.get((ValueKey<?>) CropFever.PANEL).orElseThrow());
        game.warp("mini2", "hub", "Apple", ONE);
        wait(3600);
        game.warp("mini3", "garden", "Apple", ONE);
        assertEquals(1L, values.get(CropFever.COUNT).orElseThrow());
        assertEquals(drops, values.get(CropFever.DROPS).orElseThrow());
        assertEquals(panel, String.valueOf((Object) values.get((ValueKey<?>) CropFever.PANEL).orElseThrow()));
        game.warp("mini4", "garden", "Pear", TWO);
        assertEquals(0L, values.get(CropFever.COUNT).orElseThrow());
    }

    @Test void repellentWarningIsNotRepeatedByAnEarlyTabList() {
        game.kernel().settings().set(Sprays.WARN_MINUTES, 2L);
        tab("Pests:", " Alive: 0", " Repellent: MAX (1m 40s)");
        game.ticks(20);
        long first = game.alerts().stream().filter(a -> a.contains("Repellent ends")).count();
        assertEquals(1, first, game.alerts().toString());
        hubAndBack("Pests:", " Alive: 0", " Repellent: MAX (1m 10s)");
        assertEquals(1, game.alerts().stream().filter(a -> a.contains("Repellent ends")).count());
    }

    @Test void composterLowIsNotRepeatedByAnEarlyTabList() {
        var low = listen("garden.composter_running_low");
        String[] tab = {"Composter:", " Organic Matter: 2k", " Fuel: 2k", " Time Left: 5m", " Stored Compost: 60"};
        tab(tab);
        assertEquals(1, low.size());
        assertTrue(game.alerts().stream().noneMatch(a -> a.contains("Composter low")), "the Garden card says it");
        hubAndBack(tab);
        assertEquals(1, low.size());
    }

    @Test void composterLowIsSaidWhereTheCardIsHidden() {
        var card = io.github.maltenn.skyblockultimate.api.Id.of("garden.hud");
        game.hud().layout().put(null, card, game.hud().defaultLayout(card).withHidden(true));
        game.hud().frame(new io.github.maltenn.skyblockultimate.core.ui.DrawList(),
                io.github.maltenn.skyblockultimate.core.hud.HudSpace.of(960, 540, 2, game.hud().layout()), java.util.Map.of(), null);
        tab("Composter:", " Organic Matter: 2k", " Fuel: 2k", " Time Left: 5m", " Stored Compost: 60");
        assertEquals(1, game.alerts().stream().filter(a -> a.contains("Composter low")).count(), game.alerts().toString());
    }

    @Test void emptyingOneOfTwoTrapsIsNoNews() {
        tab("Pest Traps: 2/3", " Full Traps: #1, #2", " No Bait: #1, #3");
        assertEquals(1, trapAlerts("full"));
        assertEquals(1, trapAlerts("needs bait"));
        tab("Pest Traps: 1/3", " Full Traps: #2", " No Bait: #3");
        assertEquals(1, trapAlerts("full"), game.alerts().toString());
        assertEquals(1, trapAlerts("needs bait"), game.alerts().toString());
        tab("Pest Traps: 2/3", " Full Traps: #1, #2", " No Bait: #1, #3");
        assertEquals(2, trapAlerts("full"));
        assertEquals(2, trapAlerts("needs bait"));
    }

    private long trapAlerts(String what) {
        return game.alerts().stream().filter(a -> a.contains("Pest trap " + what)).count();
    }

    @Test void visitorLogKeepsTheFullQueueReadBeforeTheProfile() {
        var gone = listen("garden.visitor_gone");
        hubAndBack("Visitors: (2)", " Duke", " Sam", " Next Visitor: Queue Full!");
        tab("Visitors: (1)", " Sam", " Next Visitor: 5m");
        wait(4);
        game.ticks(20);
        assertEquals(List.of(Map.of("name", "Duke", "outcome", "left")), gone);
    }
}
