package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.time.SkyblockEvent;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.ui.*;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class ContestCalendarTest {
    private static final String PROFILE = "12345678-1234-1234-1234-123456789ab1";
    private static final String LINE = "12:00 am-11:59 pm: Jacob's Farming Contest";
    /** Winter 1st, Year 531, as in the recording of 2026-12-14. */
    private static final Instant DAY = SkyblockCalendar.startOf(531, new SkyblockDate(SkyblockDate.Season.WINTER, 1));
    private Instant now = DAY.minusSeconds(3600);
    private final List<Map<String, Object>> soon = new ArrayList<>();
    private ReplayHarness game;
    private Values values;

    @BeforeEach void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        game.services().triggers().listen(Id.of("garden.contest_soon"), soon::add);
        game.warp("mini1", "hub", "Apple", PROFILE);
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private static SlotItem day(int slot, int day, String... lore) {
        return new SlotItem(slot, "minecraft:wheat", null, day, GameText.of("Day " + day),
                Arrays.stream(lore).map(GameText::of).toList());
    }

    private void month() {
        game.accept(new Facts.MenuOpened(1, GameText.of("Winter, Year 531"), 54));
        game.accept(new Facts.MenuContents(1, List.of(
                day(1, 1, LINE, "○ Sugar Cane", "○ Potato", "\uE051 Sunflower", "All day: Bonus Fishing Festival"),
                day(2, 2, "No events"),
                day(4, 4, LINE + " (01h 16m 15s)", "○ Sugar Cane", "\uE051 Mushroom", "○ Cocoa Beans"),
                day(11, 10, LINE + " (7h)", "\uE051 Wheat", "○ Potato", "○ Melon Slice"),
                day(12, 13, "12:00 am-12:41 am: 65,824th Dark Auction (30h)"))));
    }

    private String panel() {
        var panels = game.services().menuPanels();
        for (int i = 0; i < 20; i++) panels.tick();
        var contents = new MenuContents(game.kernel().services().get(SkyblockState.class).menu(), List.of());
        if (panels.update(contents, Themes.MODERN, new ElementLayout(new FixedWidthMeasurer())).height() == 0) return "";
        var canvas = new TextCanvas(300, 80);
        panels.drawList().replay(canvas);
        return canvas.toString();
    }

    private boolean marked(int slot) {
        var menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
        return game.services().slotOverlays().menuSlotDecoration(menu.item(slot).orElseThrow(), menu)
                .filter(d -> d.highlight().isPresent()).isPresent();
    }

    private void wait(Duration time) {
        now = now.plus(time);
        game.ticks(21);
    }

    @Test void readsTheRecordedMonth() {
        month();
        var read = ContestSchedule.read(game.kernel().services().get(SkyblockState.class).menu().orElseThrow());
        assertEquals(Set.of(1, 4, 11), read.keySet());
        assertEquals(List.of("Sugar Cane", "Potato", "Sunflower"), read.get(1).crops());
        assertEquals("Sunflower", read.get(1).boosted());
        assertEquals("Mushroom", read.get(4).boosted());
        assertEquals(List.of("Wheat", "Potato", "Melon"), read.get(11).crops());
        assertEquals(DAY, read.get(1).start());
        assertTrue(SkyblockEvent.JACOBS_CONTEST.current(DAY).isActive(DAY));
        assertEquals(3, values.get(ContestCalendar.KNOWN).orElseThrow());
        assertEquals("Sugar Cane, Potato, Sunflower", values.get(ContestCalendar.CROPS).orElseThrow());
        assertEquals(3600, values.get(ContestCalendar.IN).orElseThrow());
        assertFalse(marked(1), "no crop chosen, nothing to point out");
        String text = panel();
        assertTrue(text.contains("3 of ") && text.contains("Choose your crops") && text.contains("other months"), text);
    }

    @Test void yourCropsOnly() {
        game.kernel().settings().set(ContestWatch.WANTED, " melon slice, MUSHROOM");
        month();
        assertFalse(marked(1));
        assertTrue(marked(4) && marked(11));
        assertEquals("Mushroom", values.get(ContestCalendar.CROPS).orElseThrow());
        assertEquals("Mushroom", values.get(ContestCalendar.BOOSTED).orElseThrow());
        String text = panel();
        assertTrue(text.contains("boosted · in 2h") && text.contains("Melon"), text);
        game.kernel().settings().set(ContestCalendar.MARKS, false);
        assertFalse(marked(4));
        game.kernel().settings().set(ContestCalendar.PANEL, false);
        assertFalse(panel().contains("Your contests"));
        game.accept(new Facts.MenuClosed(1));
        wait(Duration.ofHours(2));
        assertEquals("Melon", values.get(ContestCalendar.CROPS).orElseThrow(), "the running contest is no longer ahead");
        assertTrue(values.get(ContestCalendar.BOOSTED).isEmpty());
    }

    /** Marc, 2026-12-28: silent until asked. The player's own rules hear of the contest all the same. */
    @Test void theGardenIsSilentUntilAsked() {
        game.warp("mini2", "garden", "Apple", PROFILE);
        tabList();
        assertEquals(1, soon.size());
        assertEquals(List.of(), game.alerts());
        game.kernel().settings().set(ContestWatch.REMIND, true);
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of()));
        tabList();
        assertEquals(1, soon.size());
        assertEquals(1, game.alerts().stream().filter(a -> a.contains("Jacob's contest")).count(), "turned on late, still said");
    }

    private void tabList() {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of("Info", "Area: Garden", "Jacob's Contest:", " Starts In: 1m", " ○ Sugar Cane", " ○ Potato", "  Sunflower")
                .stream().map(GameText::of).toList()));
        game.ticks(40);
    }

    @Test void remindsOnceOnAnyIslandAndOnlyWhenAsked() {
        game.services().trackers().tracker(Id.of("garden.farm_start")).setLabel("pin_potato_7", "-96,68,96,100");
        game.kernel().settings().set(ContestWatch.WANTED, "Potato");
        month();
        game.accept(new Facts.MenuClosed(1));
        wait(Duration.ofMinutes(59));
        assertTrue(soon.isEmpty(), "off until chosen");
        game.kernel().settings().set(ContestCalendar.REMIND, true);
        game.ticks(21);
        assertEquals(1, soon.size());
        assertEquals("Sugar Cane, Potato, Sunflower", soon.getFirst().get("crops"));
        assertTrue(game.alerts().contains("title Jacob's contest in 1m · Sugar Cane, Potato, Sunflower · Potato on Plot 7"),
                game.alerts().toString());
        assertEquals(List.of(), game.newsInChat(), "asked for, so it shows");
        game.warp("mini2", "garden", "Apple", PROFILE);
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of("Info", "Area: Garden", "Jacob's Contest:", " Starts In: 1m", " ○ Sugar Cane", " ○ Potato", "  Sunflower")
                .stream().map(GameText::of).toList()));
        game.ticks(40);
        assertEquals(1, soon.size(), "the tab list has the same contest");
        assertEquals(1, game.alerts().stream().filter(a -> a.contains("Jacob's contest")).count());
        // The next one has none of the chosen crops.
        wait(Duration.ofMinutes(60));
        assertEquals(1, soon.size());
    }

    @Test void survivesWarpsAndForgetsThePast() {
        month();
        game.warp("mini3", "combat_1", "Apple", PROFILE);
        assertEquals(3, values.get(ContestCalendar.KNOWN).orElseThrow());
        wait(Duration.ofHours(3));
        assertEquals(1, values.get(ContestCalendar.KNOWN).orElseThrow());
        wait(Duration.ofDays(6));
        assertTrue(values.get(ContestCalendar.KNOWN).isEmpty() && values.get(ContestCalendar.CROPS).isEmpty());
    }

    @Test void savesAndCountsTheYear() {
        var schedule = new ContestSchedule();
        var contest = new ContestSchedule.Contest(100, List.of("Wheat", "Melon", "Wild Rose"), "Melon");
        assertTrue(schedule.put(contest));
        assertFalse(schedule.put(contest));
        schedule.put(new ContestSchedule.Contest(103, List.of("Cactus"), ""));
        var loaded = new ContestSchedule();
        loaded.restore(schedule.encode() + ";broken;5:99:0;:::");
        assertEquals(schedule.encode(), loaded.encode());
        assertEquals(List.of(contest), List.copyOf(loaded.ahead(SkyblockCalendar.startOfDay(99))).subList(0, 1));
        var year = SkyblockCalendar.startOf(531, new SkyblockDate(SkyblockDate.Season.EARLY_SPRING, 1));
        assertEquals(124, ContestSchedule.left(year.minusSeconds(1).plusSeconds(1)));
        assertEquals(123, ContestSchedule.left(year.plusSeconds(1200)));
        assertEquals(0, ContestSchedule.left(year.minusSeconds(1)));
        assertTrue(ContestWatch.wanted("Melon", List.of("Melon Slice")));
    }
}
