package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem.PetIdentity;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.time.SkyblockEvent;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.features.items.CalendarTime.LocalTimes;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SlotFactsTest {
    private static final Instant NOW = Instant.parse("2026-12-23T01:00:00Z");
    private static final LocalTimes UTC = new LocalTimes(ZoneOffset.UTC, Locale.UK);
    private static final String SQUID = "[Lvl 8] Squid";

    private static MenuItem icon(String name, int count, String... lore) {
        return new MenuItem(10, "minecraft:paper", Optional.empty(), count, name, List.of(lore));
    }

    private static String timer(LocalTimes times, Instant now, String line) {
        return times.events(icon("Festival", 1, line), now).getFirst().line().text().replace('\u202f', ' ');
    }

    @Test void precisionAndZones() {
        LocalTimes us = new LocalTimes(ZoneOffset.UTC, Locale.US);
        assertEquals("about Fri 9 PM", timer(us, NOW.plusSeconds(86400), "Starts in: 44h"));
        assertEquals("about Thu 08", timer(UTC, NOW, "Ends in: 1d 7h"));
        assertEquals("Wed 01:23", timer(UTC, NOW, "Starts in: 23m"));
        assertEquals("Wed 01:05", timer(UTC, NOW, "Ends in: 5m 3s"));
        assertEquals("about Thu 17", timer(UTC, NOW, "All day: Traveling Zoo (40h)"));
        assertEquals("Sun 3:13 AM", timer(new LocalTimes(ZoneId.of("America/New_York"), Locale.US),
                Instant.parse("2026-03-08T06:50:00Z"), "Starts in: 23m"));
    }

    @Test void timerPositionsAndPastEvents() {
        var lines = UTC.events(icon("Festival", 1, "Starts in: 44h", "Event lasts for 1h!", "Ends in: 23h",
                "Event lasts for 1d 7h!", "Starts in: -3m", "Starts in: 0s", "Starts in: 3m)"), NOW);
        assertEquals(2, lines.size());
        assertEquals(0, lines.getFirst().after());
        assertEquals(2, lines.getLast().after());
        var event = SkyblockEvent.SPOOKY_FESTIVAL;
        var window = event.current(NOW);
        var expected = DateTimeFormatter.ofPattern("EEE HH:mm", Locale.UK).withZone(ZoneOffset.UTC);
        assertEquals(expected.format(window.start()), UTC.events(icon(event.displayName(), 1, "Starts in: 44h"),
                window.start().minusSeconds(44 * 3600 + 1300)).getFirst().line().text());
        assertEquals(expected.format(window.end()), UTC.events(icon(event.displayName(), 1, "Ends in: 23m"),
                window.end().minusSeconds(1390)).getFirst().line().text());
    }

    @Test void cutOffCountdownsStillShowTheRealMinute() {
        var bonus = Instant.parse("2026-12-14T18:55:00Z");
        for (int millis : new int[] {0, 400, 999}) {
            assertEquals("Mon 18:55", timer(UTC, bonus.minusSeconds(16579).minusMillis(millis), "Starts in: 4h 36m 19s"));
        }
        assertEquals("Mon 18:55", timer(UTC, bonus.minusSeconds(4 * 3600 + 36 * 60 + 19), "Starts in: 4h 36m"));
        assertEquals("about Mon 19", timer(UTC, bonus.minusSeconds(4 * 3600), "Starts in: 4h"));
        // A numbered icon is still the event on the clock.
        var event = SkyblockEvent.NEW_YEAR;
        var start = event.current(NOW).start();
        var expected = DateTimeFormatter.ofPattern("EEE HH:mm", Locale.UK).withZone(ZoneOffset.UTC);
        assertEquals(expected.format(start), UTC.events(icon("531st New Year Celebration", 1, "Starts in: 13h"),
                start.minusSeconds(13 * 3600 + 3000)).getFirst().line().text());
    }

    @Test void clockStylesTheGameCanDraw() {
        var quebec = new LocalTimes(ZoneOffset.UTC, Locale.CANADA_FRENCH);
        assertTrue(timer(quebec, NOW, "Starts in: 20h").endsWith(" 21"), timer(quebec, NOW, "Starts in: 20h"));
        var us = new LocalTimes(ZoneOffset.UTC, Locale.US);
        assertEquals("Wed 1:23 AM", us.events(icon("Festival", 1, "Starts in: 23m"), NOW).getFirst().line().text());
    }

    @Test void aProfileIdAfterTheMenuKeepsWhatItShows(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> NOW, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        var id = new Facts.Chat(GameText.of("Profile ID: " + new UUID(0, 1)), false);
        game.warp("mini1", "hub", "Apple", new UUID(0, 1).toString()).ticks(2);
        arrive(game, "mini2");
        game.accept(new Facts.MenuOpened(1, GameText.of("Pets"), 54));
        game.accept(new Facts.MenuContents(1, List.of(squid(10, 1, true), squid(11, 2, false))));
        game.accept(id);
        assertEquals(List.of(10), marked(game, page(game)));
        arrive(game, "mini3");
        game.accept(new Facts.MenuOpened(2, GameText.of("Calendar and Events"), 54));
        game.accept(new Facts.MenuContents(2, List.of(new SlotItem(10, "minecraft:paper", null, 1,
                GameText.of("Festival"), List.of(GameText.of("Starts in: 44h"))))));
        game.accept(id);
        assertEquals(1, game.services().tooltips().menuLines(page(game), page(game).items().getFirst()).size());
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private static void arrive(ReplayHarness game, String server) {
        game.accept(new Facts.Connection(true));
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location(server, "SKYBLOCK", null, "hub", null));
    }

    @Test void theDespawnButtonDecidesBetweenTwinsWithoutUuid() {
        var used = icon(SQUID, 1, "RARE PET", "Click to despawn!");
        var twin = new MenuItem(11, "minecraft:player_head", Optional.empty(), 1, SQUID, List.of("RARE PET"));
        assertEquals(10, new PetActive().select(pets(twin, used), null));
    }

    @Test void daysAndInvalidMonths() {
        for (int day : List.of(1, 31)) {
            var date = new SkyblockDate(SkyblockDate.Season.EARLY_SPRING, day);
            var expected = DateTimeFormatter.ofPattern("EEE HH:mm", Locale.UK).withZone(ZoneOffset.UTC)
                    .format(SkyblockCalendar.startOf(473, date));
            assertEquals(expected, UTC.day("Early Spring, Year 473", icon("Day " + day, day)).getFirst().line().text());
        }
        assertTrue(UTC.day("Spring, Year 473", icon("Day 3", 32)).isEmpty());
        assertTrue(UTC.day("Late May, Year 473", icon("Day 3", 3)).isEmpty());
        assertTrue(UTC.day("Spring, Year 473", icon("Back", 1)).isEmpty());
        assertTrue(UTC.day("Spring, Year 473", icon("Day 32", 32)).isEmpty());
    }

    @Test void requireUniqueFullNameLevelAndTierWithoutUuid() {
        var active = new PetActive();
        var current = new PetActive.Name("Squid", 8, "RARE");
        var one = icon(SQUID, 1, "RARE PET");
        var two = new MenuItem(11, "minecraft:player_head", Optional.empty(), 1, SQUID, List.of("RARE PET"));
        assertEquals(10, active.select(pets(one), current));
        assertEquals(10, active.select(pets(icon("⭐ " + SQUID, 1, "RARE PET")), current), "a favourite");
        assertEquals(-1, active.select(pets(one, two), current));
        assertEquals(-1, active.select(pets(icon(SQUID, 1, "COMMON PET")), current));
        assertEquals(-1, active.select(pets(icon("[Lvl 9] Squid", 1, "RARE PET")), current));
        assertEquals(-1, active.select(pets(icon("[Lvl 8] Bee", 1, "RARE PET")), current));
    }

    private static Menu pets(MenuItem... items) {
        return new Menu("pets", "Pets", Optional.empty(), 54, List.of(items));
    }

    private static SlotItem squid(int slot, int uuid, Boolean active) {
        return new SlotItem(slot, "minecraft:player_head", "PET", 1, GameText.of(SQUID), List.of(), false,
                new PetIdentity(new UUID(0, uuid), Rarity.RARE, active));
    }

    private static Menu page(ReplayHarness game) {
        return game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
    }

    private static List<Integer> marked(ReplayHarness game, Menu menu) {
        return menu.items().stream().filter(item -> game.services().slotOverlays().menuSlotDecoration(item, menu)
                .filter(d -> d.outline().isPresent()).isPresent()).map(MenuItem::slot).toList();
    }

    @Test void twinsAndUpdatesOnSearchPage(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> NOW, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini1", "hub", "Apple", new UUID(0, 1).toString()).ticks(2);
        game.accept(new Facts.MenuOpened(1, GameText.of("(2/3) Pets: \"s\""), 54));
        game.accept(new Facts.MenuContents(1, List.of(squid(10, 1, true), squid(11, 2, false))));
        assertEquals(List.of(10), marked(game, page(game)));
        game.accept(new Facts.MenuOpened(1, GameText.of("Pets (3/3)"), 54));
        // The server can omit the flag after paging. Follow the owned UUID even when the slots swap.
        game.accept(new Facts.MenuContents(1, List.of(squid(10, 2, null), squid(11, 1, null))));
        assertEquals(List.of(11), marked(game, page(game)));
        game.accept(new Facts.MenuContents(1, List.of(squid(10, 1, true), squid(11, 2, true))));
        assertTrue(marked(game, page(game)).isEmpty());
        game.accept(new Facts.MenuContents(1, List.of(squid(10, 1, false), squid(11, 2, true))));
        assertEquals(List.of(11), marked(game, page(game)));
        game.accept(new Facts.MenuContents(1, List.of(squid(10, 1, false), squid(11, 2, false))));
        assertTrue(marked(game, page(game)).isEmpty());
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    @Test void frozenUntilNewReadingAndQuietAcrossProfiles(@TempDir Path folder) {
        var clock = new AtomicReference<>(NOW);
        var game = ReplayHarness.withServices(folder, clock::get, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini1", "hub", "Apple", new UUID(0, 1).toString()).ticks(2);
        game.accept(new Facts.MenuOpened(1, GameText.of("Calendar and Events"), 54));
        var timer = new SlotItem(10, "minecraft:paper", null, 1, GameText.of("Festival"),
                List.of(GameText.of("Starts in: 44h")));
        game.accept(new Facts.MenuContents(1, List.of(timer)));
        var tooltips = game.services().tooltips();
        var old = page(game);
        var lines = tooltips.menuLines(old, old.items().getFirst());
        assertEquals(1, lines.size());
        clock.set(NOW.plusSeconds(3600));
        game.accept(new Facts.MenuContents(1, List.of(timer, squid(12, 1, true))));
        assertSame(lines, tooltips.menuLines(page(game), page(game).items().getFirst()));
        game.warp("mini2", "hub", "Pear", new UUID(0, 2).toString()).ticks(2);
        assertTrue(tooltips.menuLines(old, old.items().getFirst()).isEmpty());
        game.accept(new Facts.MenuOpened(2, GameText.of("Early Spring, Year 473"), 54));
        game.accept(new Facts.MenuContents(2, List.of(new SlotItem(10, "minecraft:paper", null, 31,
                GameText.of("Day 31"), List.of()))));
        assertEquals(-1, tooltips.menuLines(page(game), page(game).items().getFirst()).getFirst().after());
        assertTrue(game.alerts().isEmpty());
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    @Test void despawningThePetTakesTheMarkAwayAtOnce(@TempDir Path folder) {
        var game = ReplayHarness.withServices(folder, () -> NOW, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini1", "hub", "Apple", new UUID(0, 1).toString()).ticks(2);
        game.accept(new Facts.MenuOpened(1, GameText.of("Pets"), 54));
        game.accept(new Facts.MenuContents(1, List.of(squid(10, 1, true), squid(11, 2, false))));
        assertEquals(List.of(10), marked(game, page(game)));
        game.accept(new Facts.Chat(GameText.of("You despawned your Squid!"), false));
        assertTrue(marked(game, page(game)).isEmpty());
        game.accept(new Facts.MenuContents(1, List.of(squid(10, 1, false), squid(11, 2, true))));
        assertEquals(List.of(11), marked(game, page(game)));
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }
}
