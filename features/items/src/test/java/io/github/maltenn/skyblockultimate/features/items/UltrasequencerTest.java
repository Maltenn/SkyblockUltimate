package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import static io.github.maltenn.skyblockultimate.features.items.Ultrasequencer.*;

import io.github.maltenn.skyblockultimate.api.ui.Size;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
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

class UltrasequencerTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private final Map<String, List<Map<String, Object>>> events = new HashMap<>();
    private static final String TITLE = "Ultrasequencer (Supreme)";
    private static final String WATCH = "Remember the pattern!";
    private static final String TIMER = "Timer: 10s";

    @BeforeEach void start(@TempDir Path folder) {
        var items = new GeneratedModule().modules().iterator().next();
        var features = items.features().stream().filter(f -> f.id().value().equals("items.ultrasequencer")).toList();
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new ModuleDescriptor(items.id(), items.dependsOn(), features));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        for (String name : List.of("round_started", "goal_reached", "finished")) {
            events.put(name, new ArrayList<>());
            game.services().triggers().listen(Id.of("items.ultra_" + name), events.get(name)::add);
        }
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "dynamic", null));
        profile(1);
    }

    private void profile(int id) {
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: " + (id == 1 ? "Apple" : "Banana")), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-00000000000" + id), false));
    }

    @AfterEach void healthy() { assertTrue(game.errors().isEmpty(), game.errors().toString()); }

    private void open(String title) { game.accept(new Facts.MenuOpened(1, GameText.of(title), 54)); }

    private void show(String status, int... slots) {
        var contents = new ArrayList<SlotItem>();
        contents.add(new SlotItem(0, "minecraft:clock", null, 1, GameText.of(status), List.of(), false));
        for (int i = 20; i <= Math.max(23, 19 + slots.length); i++) {
            String name = "Pane";
            for (int j = 0; j < slots.length; j++) if (slots[j] == i) name = Integer.toString(j + 1);
            contents.add(new SlotItem(i, "minecraft:glass_pane", null, 1, GameText.of(name), List.of(), false));
        }
        game.accept(new Facts.MenuContents(1, contents));
    }

    private void check(String name) {
        var icon = GuardMenus.iconItem(new GuardMenus.Icon(name, List.of()), 1);
        assertTrue(game.services().itemGuard().check(icon, Action.MENU).isEmpty());
    }

    private void click(int slot) {
        var item = menu().item(slot).orElseThrow();
        assertEquals(Size.ZERO, game.services().menuPanels().hover(menu(), item, false, Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer())));
        check(item.name());
    }

    private String number(int slot) {
        return game.services().slotOverlays().menuSlotDecoration(menu().item(slot).orElseThrow(), menu())
                .flatMap(mark -> mark.text()).orElse("");
    }

    private Menu menu() { return game.kernel().services().get(SkyblockState.class).menu().orElseThrow(); }

    private int tint(int slot) {
        return game.services().slotOverlays().menuSlotDecoration(menu().item(slot).orElseThrow(), menu())
                .map(mark -> mark.highlight().orElse(0)).orElse(0);
    }

    private String panel() {
        var panels = game.services().menuPanels();
        var canvas = new TextCanvas(320, 300);
        panels.update(new MenuContents(Optional.of(menu()), List.of()), Themes.MODERN,
                new ElementLayout(new FixedWidthMeasurer()));
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    @Test void clickAndXpGoalsRequireFinishingTheTargetRound() {
        checkGoals("Supreme", 7, 20);
        game.accept(new Facts.MenuClosed(1));
        checkGoals("Metaphysical", 9, 20);
    }

    private void checkGoals(String stake, int clicks, int cap) {
        open("Ultrasequencer (" + stake + ")");
        for (int n = clicks - 1; n <= cap + 1; n++) {
            int[] slots = java.util.stream.IntStream.range(20, 20 + n).toArray();
            show(WATCH, slots);
            show(TIMER);
            assertEquals((long) slots.length, values.get(ROUND).orElseThrow());
            String text = panel();
            String expected = n <= clicks ? "~" + clicks : n <= cap ? "XP until " + cap : "Clicks and XP full";
            assertTrue(text.contains(expected), stake + " " + n + " " + text);
        }
    }

    @Test void threeRoundsAndHistory() {
        assertTrue(game.services().itemGuard().isEmpty());
        settings.set(GOAL_LINE, true);
        open("Ultrasequencer ➜ Stakes");
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(3, "minecraft:book", null, 1,
                GameText.of("Supreme"), List.of(GameText.of("Series of 1:")), false))));
        open(TITLE);
        assertFalse(game.services().itemGuard().isEmpty());
        int round = 0;
        for (var slots : List.of(new int[]{20}, new int[]{22, 21}, new int[]{21, 20, 22})) {
            round++;
            show(WATCH, slots);
            click(slots[0]);
            assertTrue(panel().contains("Seen"));
            assertEquals("watch", values.get(PHASE).orElseThrow());
            assertEquals("", number(slots[0]));
            show(TIMER);
            assertEquals("supreme", values.get(TIER).orElseThrow());
            assertEquals("repeat", values.get(PHASE).orElseThrow());
            assertEquals((long) round, values.get(ROUND).orElseThrow());
            assertEquals(1L, values.get(GOAL).orElseThrow());
            assertEquals(round, events.get("round_started").size());
            assertEquals(Map.of("tier", "supreme", "round", (long) round), events.get("round_started").getLast());
            click(23);
            assertEquals(0L, values.get(STEP).orElseThrow());
            for (int i = 0; i < round; i++) {
                int slot = slots[i];
                assertEquals(i + 1L, values.get(NEXT).orElseThrow());
                assertEquals(Integer.toString(i + 1), number(slot));
                assertEquals(0x603adf86, tint(slot));
                assertTrue(panel().contains("Next"));
                assertTrue(panel().contains("Step"));
                if (slot == 21) assertTrue(panel().contains("row 3, column 4"));
                click(slot);
                assertEquals(i + 1L, values.get(STEP).orElseThrow());
                assertEquals("", number(slot));
            }
            assertTrue(values.get(NEXT).isEmpty());
            assertEquals((long) round, values.get(BEST).orElseThrow());
        }
        open("Experiment Over");
        game.accept(new Facts.MenuClosed(1));
        assertTrue(game.services().itemGuard().isEmpty());
        assertEquals(List.of(Map.of("tier", "supreme", "rounds", 3L)), events.get("finished"));
        assertEquals(List.of(Map.of("tier", "supreme", "round", 2L)), events.get("goal_reached"));
        assertEquals(1, game.alerts().size());
        open("Ultrasequencer (Metaphysical)");
        assertEquals(0L, values.get(BEST).orElseThrow());
        assertEquals(9L, values.get(GOAL).orElseThrow());
        open(TITLE);
        assertEquals(3L, values.get(BEST).orElseThrow());
        profile(2);
        assertTrue(values.get(TIER).isEmpty());
        assertTrue(game.services().itemGuard().isEmpty());
        game.accept(new Facts.MenuClosed(1));
        open(TITLE);
        assertEquals(0L, values.get(BEST).orElseThrow());
        assertEquals(7L, values.get(GOAL).orElseThrow());
    }

    @Test void unchangedMenuAndLiveSettings() {
        game.services().trackers().tracker(Id.of("items.ultrasequencer")).setLabel("best.supreme", "oops");
        open(TITLE);
        assertEquals(0L, values.get(BEST).orElseThrow());
        show(WATCH, 21, 22);
        open(TITLE);
        show(TIMER);
        check("Pane");
        assertEquals("1", number(21));
        assertEquals(0x283adf86, tint(22));
        settings.set(LOOK_AHEAD, false);
        assertEquals(0, tint(22));
        settings.set(NUMBERS, false);
        assertEquals("", number(21));
        assertEquals(0x603adf86, tint(21));
        settings.set(MARK_NEXT, false);
        assertEquals(0, tint(21));
        settings.set(NUMBERS, true);
        settings.set(MARK_NEXT, true);
        click(21);
        assertEquals(0x603adf86, tint(22));
        settings.set(FOLLOW, false);
        assertTrue(game.services().itemGuard().isEmpty());
        assertEquals("1", number(21));
        assertEquals("2", number(22));
        assertEquals(0, tint(22));
        assertTrue(values.get(NEXT).isEmpty());
        assertTrue(panel().contains("~7"));
        for (String label : List.of("Next", "Place", "Step")) assertFalse(panel().contains(label));
        settings.set(PANEL, false);
        assertFalse(panel().contains("Ultrasequencer"));
        settings.set(FOLLOW, true);
        assertFalse(game.services().itemGuard().isEmpty());
        settings.set(Setting.toggle("items.ultrasequencer.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(game.services().itemGuard().isEmpty());
        assertTrue(values.get(ROUND).isEmpty());
        assertEquals("", number(22));
        assertEquals(0, tint(22));
    }

    @Test void hoverSurvivesRedrawButNotNewRound() {
        open(TITLE);
        show(WATCH, 20);
        show(TIMER);
        click(21);
        show(WATCH, 21, 22);
        show(TIMER);
        check("Pane");
        assertEquals(0L, values.get(STEP).orElseThrow());
        assertEquals("1", number(21));
        assertEquals(Size.ZERO, game.services().menuPanels().hover(menu(), menu().item(22).orElseThrow(),
                false, Themes.MODERN, new ElementLayout(new FixedWidthMeasurer())));
        click(21);
        assertEquals(1L, values.get(STEP).orElseThrow());
        assertEquals(Size.ZERO, game.services().menuPanels().hover(menu(), menu().item(22).orElseThrow(),
                false, Themes.MODERN, new ElementLayout(new FixedWidthMeasurer())));
        settings.set(PANEL, false);
        check("Pane");
        assertEquals(2L, values.get(STEP).orElseThrow());
    }

    @Test void otherMenusAndCloseAfterUntrackedRound() {
        for (String other : List.of("Chronomatron (High)", "Superpairs (High)")) {
            open(other);
            show(WATCH, 20);
            assertTrue(game.services().itemGuard().isEmpty());
            assertTrue(values.get(TIER).isEmpty());
            assertFalse(panel().contains("Ultrasequencer"));
        }
        open(TITLE);
        show(WATCH, 20);
        show(TIMER);
        click(23);
        show(WATCH, 23, -1, 22);
        show(TIMER);
        check("Pane");
        assertEquals("3", number(22));
        assertTrue(panel().contains("Missed a number"));
        assertFalse(panel().contains("Next"));
        game.accept(new Facts.MenuClosed(1));
        assertEquals(List.of(Map.of("tier", "supreme", "rounds", 1L)), events.get("finished"));
        assertTrue(game.services().itemGuard().isEmpty());
    }
}
