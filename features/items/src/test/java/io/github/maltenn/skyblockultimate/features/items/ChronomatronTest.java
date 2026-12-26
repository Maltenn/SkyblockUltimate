package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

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

class ChronomatronTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;
    private final Map<String, List<Map<String, Object>>> events = new HashMap<>();
    private static final String TITLE = "Chronomatron (High)";
    private static final String WATCH = "Remember the pattern!";
    private static final String TIMER = "Timer: 10s";

    @BeforeEach void start(@TempDir Path folder) {
        var items = new GeneratedModule().modules().iterator().next();
        var features = items.features().stream().filter(f -> f.id().value().equals("items.chronomatron")).toList();
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new ModuleDescriptor(items.id(), items.dependsOn(), features));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        for (String name : List.of("round_started", "repeat", "goal_reached", "finished")) {
            events.put(name, new ArrayList<>());
            game.services().triggers().listen(Id.of("items.chrono_" + name), events.get(name)::add);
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

    private SlotItem slot(int index, String id, String name, boolean lit) {
        return new SlotItem(index, "minecraft:" + id, null, 1, GameText.of(name), List.of(), lit);
    }

    private void show(int round, String status, int light) {
        game.accept(new Facts.MenuContents(1, List.of(slot(4, "clock", status, false),
                slot(6, "paper", "Round: " + round, false),
                slot(1, "red_stained_glass", "Red", light == 1),
                slot(2, "blue_stained_glass", "Blue", light == 2))));
    }

    private void click(String name) {
        var icon = GuardMenus.iconItem(new GuardMenus.Icon(name, List.of()), 1);
        assertTrue(game.services().itemGuard().check(icon, Action.MENU).isEmpty());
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
        checkGoals("High", 9, 15);
        game.accept(new Facts.MenuClosed(1));
        checkGoals("Metaphysical", 12, 15);
    }

    private void checkGoals(String stake, int clicks, int cap) {
        open("Chronomatron (" + stake + ")");
        for (int n = clicks - 1; n <= cap + 1; n++) {
            for (int beat = 0; beat < n; beat++) show(n, WATCH, 1 + beat % 2);
            show(n, TIMER, 0);
            assertEquals((long) n, values.get(Chronomatron.LENGTH).orElseThrow());
            assertEquals((long) n, values.get(Chronomatron.ROUND).orElseThrow());
            String text = panel();
            String expected = n <= clicks ? "about " + clicks : n <= cap ? "XP until " + cap : "Clicks and XP full";
            assertTrue(text.contains(expected), stake + " " + n + " " + text);
        }
    }

    @Test void gameAndProfileHistory() {
        assertTrue(game.services().itemGuard().isEmpty());
        open("Chronomatron ➜ Stakes");
        game.accept(new Facts.MenuContents(1, List.of(new SlotItem(3, "minecraft:book", null, 1,
                GameText.of("High"), List.of(GameText.of("Chain of 1:")), false))));
        open(TITLE);
        assertFalse(game.services().itemGuard().isEmpty());
        for (int i = 1; i <= 3; i++) {
            show(i, WATCH, 1);
            click("Red");
            click("Blue");
            assertTrue(panel().contains("Seen"));
            assertEquals("watch", values.get(Chronomatron.PHASE).orElseThrow());
            assertEquals(0, tint(1));
            if (i >= 2) show(i, WATCH, 2);
            if (i == 3) show(i, WATCH, 1);
            show(i, TIMER, 0);
            assertEquals("high", values.get(Chronomatron.TIER).orElseThrow());
            assertEquals((long) i, values.get(Chronomatron.ROUND).orElseThrow());
            assertEquals((long) i, values.get(Chronomatron.LENGTH).orElseThrow());
            assertEquals(1L, values.get(Chronomatron.GOAL).orElseThrow());
            click("Blue");
            click("Missing");
            assertEquals("Red", values.get(Chronomatron.NEXT).orElseThrow());
            assertTrue(panel().contains("Red"));
            assertEquals(0x603adf86, tint(1));
            click("Red");
            assertEquals(1L, values.get(Chronomatron.STEP).orElseThrow());
            if (i >= 2) {
                assertTrue(panel().contains("Blue"));
                assertEquals(0x603adf86, tint(2));
                click("Blue");
            }
            if (i == 3) click("Red");
            assertTrue(values.get(Chronomatron.NEXT).isEmpty());
            assertEquals((long) i, values.get(Chronomatron.BEST).orElseThrow());
        }
        open("Experiment Over");
        game.accept(new Facts.MenuClosed(1));
        assertTrue(game.services().itemGuard().isEmpty());
        assertTrue(values.get(Chronomatron.BEST).isEmpty());
        assertEquals(3, events.get("round_started").size());
        assertEquals(3, events.get("repeat").size());
        assertEquals(true, events.get("repeat").getLast().get("trusted"));
        assertEquals(1, events.get("goal_reached").size());
        assertEquals(List.of(Map.of("tier", "high", "rounds", 3L)), events.get("finished"));
        assertTrue(game.alerts().isEmpty());
        open(TITLE);
        assertEquals(3L, values.get(Chronomatron.BEST).orElseThrow());
        profile(2);
        assertTrue(values.get(Chronomatron.BEST).isEmpty());
        game.accept(new Facts.MenuClosed(1));
        open(TITLE);
        assertEquals(0L, values.get(Chronomatron.BEST).orElseThrow());
    }

    @Test void goalLineOnlyOnceAndBestSeparateByStake() {
        open(TITLE);
        settings.set(Chronomatron.GOAL_LINE, true);
        show(10, WATCH, 1);
        show(10, TIMER, 0);
        assertTrue(panel().contains("Missed a color"));
        assertFalse(panel().contains("Next"));
        show(11, WATCH, 2);
        assertEquals(1, game.alerts().size());
        assertEquals(1, events.get("goal_reached").size());
        assertEquals(10L, values.get(Chronomatron.BEST).orElseThrow());
        open("Chronomatron (Metaphysical)");
        assertEquals(0L, values.get(Chronomatron.BEST).orElseThrow());
        assertEquals(12L, values.get(Chronomatron.GOAL).orElseThrow());
    }

    @Test void liveChangesAndUnchangedMenu() {
        open(TITLE);
        show(2, WATCH, 1);
        show(2, WATCH, 2);
        show(2, TIMER, 0);
        assertEquals(0x283adf86, tint(2));
        settings.set(Chronomatron.LOOK_AHEAD, false);
        assertEquals(0, tint(2));
        settings.set(Chronomatron.MARK_NEXT, false);
        assertEquals(0, tint(1));
        settings.set(Chronomatron.MARK_NEXT, true);
        click("Red");
        assertEquals(0, tint(1));
        assertEquals(0x603adf86, tint(2));
        settings.set(Chronomatron.FOLLOW, false);
        assertTrue(game.services().itemGuard().isEmpty());
        assertEquals(0, tint(2));
        assertTrue(panel().contains("Chronomatron"));
        assertFalse(panel().contains("Next"));
        assertFalse(panel().contains("Step"));
        assertTrue(values.get(Chronomatron.NEXT).isEmpty());
        settings.set(Chronomatron.PANEL, false);
        assertFalse(panel().contains("Chronomatron"));
        settings.set(Chronomatron.FOLLOW, true);
        assertFalse(game.services().itemGuard().isEmpty());
        settings.set(Setting.toggle("items.chronomatron.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(values.get(Chronomatron.ROUND).isEmpty());
        assertTrue(game.services().itemGuard().isEmpty());
        assertEquals(0, tint(2));
    }

    @Test void otherGamesAndCloseAfterUnfollowedRound() {
        for (var other : List.of("Ultrasequencer (High)", "Superpairs (High)")) {
            open(other);
            show(1, WATCH, 1);
            assertTrue(game.services().itemGuard().isEmpty());
            assertTrue(values.get(Chronomatron.TIER).isEmpty());
            assertFalse(panel().contains("Chronomatron"));
        }
        open(TITLE);
        show(1, WATCH, 1);
        show(1, TIMER, 0);
        show(2, WATCH, 1);
        game.accept(new Facts.MenuClosed(1));
        assertEquals(List.of(Map.of("tier", "high", "rounds", 1L)), events.get("finished"));
        assertTrue(game.services().itemGuard().isEmpty());
    }
}
