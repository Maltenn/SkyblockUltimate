package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Minister;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Perk;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Snapshot;
import io.github.maltenn.skyblockultimate.api.skyblock.Election.Term;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.time.SkyblockEvent;
import io.github.maltenn.skyblockultimate.domain.fact.*;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

/** The zoo's pet and the minister, from the calendar as recorded live on 2026-12-14. */
class CalendarNotesTest {
    @TempDir Path folder;
    private Instant now = Instant.parse("2026-12-25T14:00:00Z");
    private ReplayHarness game;
    private int window;

    @BeforeEach void setup() {
        game = ReplayHarness.withServices(folder, () -> now, f -> Set.of("everyday.event_timers", "everyday.mayor")
                .contains(f.id().value()), new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
    }

    @AfterEach void healthy() { assertEquals(List.of(), game.errors()); }

    private static SlotItem icon(int slot, String name, String... lore) {
        return new SlotItem(slot, "minecraft:player_head", null, 1, GameText.of(name),
                Arrays.stream(lore).map(GameText::of).toList());
    }

    private List<String> hover(String title, SlotItem... items) {
        game.accept(new Facts.MenuOpened(++window, GameText.of(title), 54));
        game.accept(new Facts.MenuContents(window, List.of(items)));
        var menu = game.kernel().services().get(io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState.class).menu().orElseThrow();
        return game.services().tooltips().menuLines(menu, menu.item(items[0].slot()).orElseThrow()).stream()
                .map(line -> line.line().text()).toList();
    }

    private static SlotItem zoo(String timer) {
        return icon(20, "Traveling Zoo", timer, "Event lasts for 1h!", "", "Oringo the Traveling Zookeeper is",
                "visiting SkyBlock with pets to trade!");
    }

    private static SlotItem mayor(String name) {
        return icon(37, "Mayor " + name, "The mayor has been elected for", "year 531 by the whole SkyBlock", "community.",
                "", "Fishing Festival", "", "The listed perks are available to", "all players until the closing of",
                "the next elections.");
    }

    private void elect(String mayor, int year, Minister minister) {
        game.election(Optional.of(new Snapshot(mayor, "key", List.of(new Perk("Fishing Festival", "")),
                Optional.ofNullable(minister), year, now, List.of(), false)));
    }

    @Test void theOrderOfTheGuide() {
        // docs/game/guides/events-calendar.md, from the wiki. SkyHanni counts year x 2, plus one for the winter zoo.
        var order = new ArrayList<String>();
        var at = Instant.parse("2026-12-26T20:55:00Z");
        for (int i = 0; i < 7; i++) {
            var window = SkyblockEvent.TRAVELING_ZOO.current(at);
            order.add(ZooPet.at(window.start()).label);
            at = window.end();
        }
        assertEquals(List.of("Lion", "Monkey", "Elephant", "Giraffe", "Blue Whale", "Tiger", "Lion"), order);
        for (int year = 530; year < 540; year++) {
            for (var season : List.of("Early Summer", "Early Winter")) {
                var date = new io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate(
                        io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate.Season.byName(season).orElseThrow(), 1);
                int index = (year * 2 + (season.equals("Early Winter") ? 1 : 0)) % 6;
                assertEquals(ZooPet.values()[index], ZooPet.at(SkyblockCalendar.startOf(year, date)), season + year);
            }
        }
    }

    @Test void theCalendarNamesThePetAndTheCheaperPlace() {
        assertEquals(List.of("", "Legendary Lion", "15M coins + 1,024 Enchanted Raw Beef"),
                hover("Calendar and Events", zoo("Starts in: 1d 6h 55m")));
        game.prices().bazaar("ENCHANTED_RAW_BEEF", 1000, 900).lowestBin("LION;4", 14_000_000);
        var lines = hover("Calendar and Events", zoo("Starts in: 1d 6h 55m"));
        assertEquals(List.of("With the items: 16M", "Auction House: from 14M"), lines.subList(3, 5));
        assertTrue(hover("Calendar and Events", zoo("Starts in: 3d 20h")).contains("Legendary Monkey"));
        assertTrue(hover("Calendar and Events", icon(20, "Spooky Festival", "Starts in: 1d 6h")).isEmpty());
        assertEquals(List.of("Legendary Giraffe"), hover("Early Winter, Year 535",
                icon(1, "Day 1", "All day: Traveling Zoo (40h)")));
        assertEquals(List.of("Legendary Elephant"), hover("Early Summer, Year 535", icon(1, "Day 1", "All day: Traveling Zoo")));
        // Near days count down in minutes and seconds too, as the festivals of the recording do.
        for (String left : List.of("(04h 36m 05s)", "(16m 15s)")) {
            assertEquals(List.of("Legendary Elephant"),
                    hover("Early Summer, Year 535", icon(1, "Day 1", "All day: Traveling Zoo " + left)), left);
        }
        game.kernel().settings().set(EventTimers.ZOO_PET, false);
        assertTrue(hover("Calendar and Events", zoo("Starts in: 1d 6h 55m")).isEmpty());
    }

    @Test void theReminderNamesThePet() {
        game.kernel().settings().set(io.github.maltenn.skyblockultimate.api.setting.Setting.toggle(
                "everyday.event_timers.remind.traveling_zoo", false), true);
        now = Instant.parse("2026-12-26T20:53:00Z");
        game.ticks(20);
        assertEquals("Lion", game.session().values().get(EventTimers.ZOO_PET_NAME).orElseThrow());
        now = Instant.parse("2026-12-26T20:54:10Z");
        game.ticks(20);
        assertTrue(game.alerts().stream().anyMatch(line -> line.contains("Zoo · Lion in 50s")), game.alerts().toString());
        assertTrue(EventTimers.describe(SkyblockEvent.TRAVELING_ZOO, game.session().values()).toString().contains("Zoo · Lion"));
    }

    @Test void theMinisterStandsUnderTheMayor() {
        int year = Term.at(now).year();
        assertTrue(hover("Calendar and Events", mayor("Marina")).isEmpty(), "unknown election");
        elect("Marina", year, new Minister("Diana", new Perk("Sharing is Caring",
                "Pets equipped in your §aExp Share §7slots gain more of the experience your active pet earns.")));
        assertEquals(List.of("", "Minister Diana", "Sharing is Caring", "Pets equipped in your Exp Share",
                "slots gain more of the experience", "your active pet earns."), hover("Calendar and Events", mayor("Marina")));
        assertTrue(hover("Calendar and Events", mayor("Cole")).isEmpty(), "another mayor than the one we know");
        assertTrue(hover("Calendar and Events", mayor("Marina"), icon(38, "Minister Diana", "x")).isEmpty(), "said already");
        elect("Marina", year, null);
        assertTrue(hover("Calendar and Events", mayor("Marina")).isEmpty(), "no minister");
        elect("Marina", year - 1, new Minister("Diana", new Perk("Sharing is Caring", "")));
        assertTrue(hover("Calendar and Events", mayor("Marina")).isEmpty(), "last term");
    }

    @Test void longDescriptionsStayWithinTheTooltip() {
        assertEquals(8, MinisterNote.wrap("word ".repeat(200)).size());
        assertEquals(List.of(), MinisterNote.wrap(""));
    }
}
