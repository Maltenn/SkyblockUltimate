package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.time.SkyblockEvent;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.time.InstantSource;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Runs the whole module through the real wiring: game session, HUD, alerts, trackers and triggers. */
class EverydayTest {
    @TempDir
    Path folder;

    /** Five seconds before a Dark Auction (minute :55), the morning of 2026-12-14. */
    private Instant now = Instant.parse("2026-12-14T16:54:55Z");
    private ReplayHarness harness;
    private Values values;

    private void start() {
        List<ModuleDescriptor> modules = new GeneratedModule().modules();
        harness = ReplayHarness.withServices(folder, (InstantSource) () -> now, modules.toArray(ModuleDescriptor[]::new));
        values = harness.kernel().services().get(Values.class);
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
    }

    /** Every reminder is off until the player asks for it. */
    private void remindOfEvents() {
        for (SkyblockEvent event : List.of(SkyblockEvent.DARK_AUCTION, SkyblockEvent.JACOBS_CONTEST, SkyblockEvent.NEW_YEAR,
                SkyblockEvent.SPOOKY_FESTIVAL, SkyblockEvent.TRAVELING_ZOO)) {
            harness.kernel().settings().set(Setting.toggle("everyday.event_timers.remind." + event.id(), false), true);
        }
    }

    private void seconds(int count) {
        for (int i = 0; i < count; i++) {
            now = now.plusSeconds(1);
            harness.ticks(20);
        }
    }

    private static Facts.Scoreboard sidebar(long purse) {
        return new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 m1A"), GameText.of(" Late Winter 14th"), GameText.of(" 8:50am"),
                        GameText.of("Purse: " + purse)));
    }

    private static Facts.Chat actionBar(String text) {
        return new Facts.Chat(GameText.of(text), true);
    }

    private static String plain(Element element) {
        return switch (element) {
            case Element.Text text -> text.spans().stream().map(Span::text).collect(Collectors.joining());
            case Element.Box box -> plain(box.child());
            case Element.ItemIcon icon -> "[" + icon.itemId() + "]";
            case Element.Flow flow -> flow.children().stream().map(EverydayTest::plain)
                    .filter(part -> !part.isEmpty()).collect(Collectors.joining(flow.horizontal() ? " " : "\n"));
            default -> "";
        };
    }

    @Test
    void localClockFormatsMidnightNoonAndSpringForward() {
        var utc = ZoneId.of("UTC");
        var evening = Instant.parse("2026-12-14T22:41:07Z");
        assertEquals("22:41", LocalTime.text(evening, utc, "24h", false));
        assertEquals("22:41:07", LocalTime.text(evening, utc, "24h", true));
        assertEquals("10:41 PM", LocalTime.text(evening, utc, "12h", false));
        assertEquals("10:41:07 PM", LocalTime.text(evening, utc, "12h", true));
        assertEquals("12:00 AM", LocalTime.text(Instant.EPOCH, utc, "12h", false));
        assertEquals("12:00 PM", LocalTime.text(Instant.EPOCH.plusSeconds(43200), utc, "12h", false));
        var eastern = ZoneId.of("America/New_York");
        var before = Instant.parse("2026-03-08T06:59:59Z");
        assertEquals("01:59:59", LocalTime.text(before, eastern, "24h", true));
        assertEquals("03:00:00", LocalTime.text(before.plusSeconds(1), eastern, "24h", true));
    }

    @Test
    void localClockValuesWorkWithHiddenCardAndReturnAfterWarp() {
        start();
        var zone = ZoneId.systemDefault();
        var card = harness.hud().widget(Id.of("everyday.local_time"));
        assertFalse(card.shownByDefault());
        assertEquals(LocalTime.text(now, zone, "24h", false), values.get(LocalTime.LOCAL).orElseThrow());
        harness.kernel().settings().set(LocalTime.FORMAT, "12h");
        harness.kernel().settings().set(LocalTime.SECONDS, true);
        seconds(1);
        String expected = LocalTime.text(now, zone, "12h", true);
        assertEquals(expected, values.get(LocalTime.LOCAL).orElseThrow());
        assertEquals((long) now.atZone(zone).getHour(), values.get(LocalTime.LOCAL_HOUR).orElseThrow());
        harness.warp("mini2", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        assertEquals(expected, values.get(LocalTime.LOCAL).orElseThrow());
        assertEquals((long) now.atZone(zone).getHour(), values.get(LocalTime.LOCAL_HOUR).orElseThrow());
    }

    @Test
    void theLocalClockKeepsTheChoicesOfItsOldName() {
        start();
        var settings = harness.kernel().settings();
        localClock(false);
        settings.set(LocalTime.OLD_FORMAT, "12h");
        settings.set(LocalTime.OLD_SECONDS, true);
        localClock(true);
        assertEquals("12h", settings.get(LocalTime.FORMAT));
        assertTrue(settings.get(LocalTime.SECONDS));
        settings.set(LocalTime.FORMAT, "24h");
        localClock(false);
        localClock(true);
        assertEquals("24h", settings.get(LocalTime.FORMAT), "Back to the default later stays there");
        assertEquals(List.of(), harness.errors());
    }

    private void localClock(boolean on) {
        harness.kernel().settings().set(io.github.maltenn.skyblockultimate.api.setting.Setting.toggle(
                "everyday.local_time.enabled", true), on);
        harness.kernel().features().refresh();
    }

    @Test
    void theLocalClockAlsoRunsOutsideSkyblock() {
        start();
        harness.accept(new Facts.Location("lobby1", "MAIN", null, null, "lobby"));
        assertFalse(values.get(EventTimers.TIME).isPresent());
        seconds(60);
        assertEquals(LocalTime.text(now, ZoneId.systemDefault(), "24h", false), values.get(LocalTime.LOCAL).orElseThrow());
        assertEquals(List.of(), harness.errors());
    }

    @Test
    void theClockShowsOnlyAroundAnEventThePlayerIsRemindedOf() {
        now = Instant.parse("2026-12-14T16:53:30Z");
        start();
        remindOfEvents();
        var settings = harness.kernel().services().get(io.github.maltenn.skyblockultimate.api.setting.Settings.class);
        assertTrue(soon(now, settings), "90 s before the Dark Auction");
        assertTrue(soon(now.plusSeconds(150), settings), "a minute after it started");
        boolean idleSomewhere = false;
        for (int minute = 0; minute < 60; minute++) {
            idleSomewhere |= !soon(now.plusSeconds(minute * 60L), settings);
        }
        assertTrue(idleSomewhere, "most of the hour the clock is off the HUD");
        settings.set(EventTimers.SOON_MINUTES, 0L);
        assertFalse(soon(now, settings), "0 minutes: only when pinned");
        settings.reset(EventTimers.SOON_MINUTES);
        settings.set(EventTimers.REMIND, false);
        assertFalse(soon(now, settings), "no reminders, no clock");
    }

    /** Marc, 2026-12-28: no reminder of any event unless the player turns it on. A whole SkyBlock year of a new player. */
    @Test
    void nobodyIsRemindedOfAnEventWithoutAsking() {
        start();
        var fired = new ArrayList<String>();
        harness.services().triggers().listen(Id.of("event.starting_soon"), fields -> fired.add((String) fields.get("event")));
        var lines = new ArrayList<String>();
        values.observe(ValueKey.of("sbu.alert.line", String.class), line -> line.ifPresent(lines::add));
        var settings = harness.kernel().settings();
        for (SkyblockEvent event : SkyblockEvent.values()) {
            if (event.needsMayor()) continue;
            now = event.current(now).end().plusSeconds(1);
            now = event.current(now).start().minusSeconds(70);
            seconds(5);
            assertFalse(soon(now, settings), event.id());
            seconds(80);
        }
        assertTrue(fired.contains("dark_auction") && fired.contains("new_year"), "the player's own rules hear of them: " + fired);
        assertEquals(List.of(), harness.alerts().stream().filter(a -> a.startsWith("title")).toList());
        assertEquals(List.of(), lines);
    }

    @Test
    void eventTimersCountDownAndRemindBeforeTheDarkAuction() {
        now = Instant.parse("2026-12-14T16:53:30Z");
        start();
        remindOfEvents();
        assertEquals(Optional.of(90L), values.get(EventTimers.secondsKey(SkyblockEvent.DARK_AUCTION)));
        assertEquals(List.of(), harness.alerts(), "no reminder yet");

        seconds(31); // past the one-minute mark
        assertEquals(List.of("title Dark Auction in 1m", "sound PING"), harness.alerts());

        seconds(60);
        assertEquals(Optional.of(true), values.get(EventTimers.activeKey(SkyblockEvent.DARK_AUCTION)));
        assertEquals(Optional.of(SkyblockCalendar.at(now).clock()), values.get(EventTimers.TIME));
        String widget = plain(EventTimers.content(values, 3, event -> false));
        assertTrue(widget.contains("Dark Auction Now"), widget);
        assertEquals(List.of(), harness.errors());
    }

    @Test
    void aSmallPurseIsNamedBeforeTheDarkAuctionOnlyWhenCoinsCanBeFetched() {
        now = Instant.parse("2026-12-14T16:49:00Z");
        start();
        remindOfEvents();
        harness.accept(sidebar(120_000));
        seconds(1);
        assertTrue(card().contains("Dark Auction in 5m 59s"), "too early to act on: " + card());
        seconds(90);
        assertTrue(card().contains("Dark Auction · bring 400k in 4m 2"), card());
        harness.accept(sidebar(400_000));
        assertTrue(card().contains("Dark Auction in 4m 2"), card());
        harness.accept(sidebar(399_999));
        seconds(210);
        assertEquals(List.of("title Dark Auction · bring 400k in 1m", "sound PING"), harness.alerts());
        assertEquals(List.of(), harness.errors());
    }

    @Test
    void theDarkAuctionNoteLeavesOutWhoCannotJoin() {
        var known = new java.util.HashMap<Object, Object>();
        var reader = new io.github.maltenn.skyblockultimate.api.value.ValueReader() {
            @Override public <T> Optional<T> get(io.github.maltenn.skyblockultimate.api.value.ValueKey<T> key) {
                return Optional.ofNullable(known.get(key)).map(key.type()::cast);
            }
        };
        java.util.function.Supplier<String> name = () -> AuctionEntry.name(SkyblockEvent.DARK_AUCTION, 60, reader);
        assertEquals("Dark Auction", name.get(), "purse not read");
        known.put(SkyblockValues.PURSE, 100_000L);
        assertEquals("Dark Auction · bring 400k", name.get(), "bank not read");
        known.put(SkyblockValues.BANK, "299k");
        assertEquals("Dark Auction", name.get(), "not enough anywhere");
        known.put(SkyblockValues.PERSONAL_BANK, "3.4M");
        assertEquals("Dark Auction · bring 400k", name.get(), "the own account beside the co-op's");
        known.remove(SkyblockValues.PERSONAL_BANK);
        known.put(SkyblockValues.BANK, "300,000");
        assertEquals("Dark Auction · bring 400k", name.get());
        known.put(SkyblockValues.PROFILE_MODE, "Bingo");
        assertEquals("Dark Auction", name.get(), "Bingo cannot join");
        known.put(SkyblockValues.PROFILE_MODE, "Stranded");
        assertEquals("Dark Auction", name.get(), "Stranded never gets to the Hub");
        known.remove(SkyblockValues.PROFILE_MODE);
        assertEquals("Traveling Zoo", AuctionEntry.name(SkyblockEvent.TRAVELING_ZOO, 60, reader));
    }

    /** Bingo is turned away at its door, Stranded never gets there: no reminder, no card for it, and not the next event. */
    @Test
    void noDarkAuctionWhereNobodyCanJoinIt() {
        for (String mode : List.of("Ⓑ Bingo", "☀ Stranded")) {
            now = Instant.parse("2026-12-14T16:53:30Z");
            start();
            remindOfEvents();
            var fired = new ArrayList<String>();
            harness.services().triggers().listenAll((id, fields) -> {
                if (id.value().startsWith("event.")) fired.add(id.value() + " " + fields.get("event"));
            });
            harness.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"), List.of(GameText.of("12/14/26 m1A"),
                    GameText.of(" Late Winter 14th"), GameText.of(" 8:50am"), GameText.of(mode), GameText.of("Purse: 5"))));
            assertTrue(values.get(SkyblockValues.PROFILE_MODE).isPresent(), mode);
            seconds(100);
            assertEquals(List.of(), harness.alerts(), mode);
            assertFalse(card().contains("Dark Auction"), card());
            assertFalse(values.get(EventTimers.NEXT).orElseThrow() == SkyblockEvent.DARK_AUCTION);
            // The player's own rules still hear of it.
            assertEquals(List.of("event.starting_soon dark_auction", "event.started dark_auction"), fired);
            assertEquals(List.of(), harness.errors());
        }
    }

    /** The clock and the cake counter want the same thing: go to the Baker. One of them says it. */
    @Test
    void theNewYearIsOneLineForItsOneErrand() {
        now = SkyblockEvent.NEW_YEAR.current(now).start().minusSeconds(90);
        start();
        remindOfEvents();
        harness.kernel().settings().set(Cakes.REMINDER, true);
        harness.kernel().settings().set(Cakes.LAST_CALL, true);
        var lines = new ArrayList<String>();
        values.observe(ValueKey.of("sbu.alert.line", String.class), line -> line.ifPresent(lines::add));
        harness.warp("mini1B", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        harness.kernel().events().post(new io.github.maltenn.skyblockultimate.api.item.InventorySnapshot(
                java.util.Map.of(0, CakeReadTest.cake(3))));
        seconds(60);
        // A warp in between forgets nothing.
        harness.warp("mini2A", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        seconds(120);
        assertEquals(1, harness.alerts().stream().filter(line -> line.startsWith("title New Year cake at the Baker in ")).count(),
                () -> harness.alerts().toString());
        assertEquals(0, lines.stream().filter(line -> line.contains("Cake")).count(), lines::toString);
        seconds(2_960);
        assertEquals(1, lines.stream().filter(line -> line.startsWith("New Year Cake: ")).count(), () -> "the last call: " + lines);
        assertEquals(List.of(), harness.errors());
    }

    @Test
    void autumnOpensNoCardDuringTheGrandFeast() {
        now = SkyblockCalendar.startOf(534, new SkyblockDate(SkyblockDate.Season.EARLY_AUTUMN, 1)).plusSeconds(60);
        start();
        var settings = harness.kernel().settings();
        for (SkyblockEvent event : SkyblockEvent.values()) {
            settings.set(io.github.maltenn.skyblockultimate.api.setting.Setting.toggle(
                    "everyday.event_timers.remind." + event.id(), false), event == SkyblockEvent.HARVEST_FEAST);
        }
        var windows = java.util.Map.of(SkyblockEvent.HARVEST_FEAST, SkyblockEvent.HARVEST_FEAST.current(now));
        assertTrue(EventTimers.soon(now, settings, windows, false, true));
        assertFalse(EventTimers.soon(now, settings, windows, true, true));
    }

    private static boolean soon(Instant at, io.github.maltenn.skyblockultimate.api.setting.Settings settings) {
        var windows = new java.util.EnumMap<SkyblockEvent, SkyblockEvent.Window>(SkyblockEvent.class);
        for (SkyblockEvent event : SkyblockEvent.values()) {
            if (!event.needsMayor()) windows.put(event, event.current(at));
        }
        return EventTimers.soon(at, settings, windows, false, true);
    }

    private void office(String name, Election.Perk perk, boolean minister) {
        harness.election(Optional.of(new Election.Snapshot(minister ? "Cole" : name, "key",
                minister ? List.of() : List.of(perk),
                minister ? Optional.of(new Election.Minister(name, perk)) : Optional.empty(),
                Election.Term.at(now).year(), now, List.of(), false)));
    }

    /** Twelve times in Marina's year, on the first of every month; never without her perk. */
    @Test
    void theFishingFestivalFollowsMarinasPerk() {
        now = SkyblockCalendar.startOf(534, new SkyblockDate(SkyblockDate.Season.SUMMER, 1)).minusSeconds(90);
        start();
        harness.kernel().settings().set(Setting.toggle("everyday.event_timers.remind.fishing_festival", false), true);
        var seconds = EventTimers.secondsKey(SkyblockEvent.FISHING_FESTIVAL);
        var active = EventTimers.activeKey(SkyblockEvent.FISHING_FESTIVAL);
        assertEquals(Optional.empty(), values.get(seconds));
        assertEquals(Optional.of(false), values.get(active));
        assertFalse(card().contains("Fishing Festival"), card());

        office("Marina", new Election.Perk("Fishing Festival", ""), false);
        seconds(1);
        assertEquals(Optional.of(89L), values.get(seconds));
        assertTrue(card().contains("Fishing Festival in 1m 2"), card());
        seconds(30);
        assertTrue(harness.alerts().contains("title Fishing Festival in 1m"), harness.alerts().toString());
        seconds(60);
        assertEquals(Optional.of(true), values.get(active));
        assertTrue(card().contains("Fishing Festival Now"), card());

        // Late Spring 1 is her last one: on the 27th somebody else takes over.
        now = SkyblockCalendar.startOf(535, new SkyblockDate(SkyblockDate.Season.LATE_SPRING, 4));
        seconds(1);
        assertEquals(Optional.empty(), values.get(seconds));
        assertEquals(Optional.of(false), values.get(active));
        assertEquals(List.of(), harness.errors());
    }

    /** The mayor is known a moment after joining: a festival that already runs did not start just then. */
    @Test
    void learningTheMayorIsNoNewsAboutARunningFestival() {
        now = SkyblockCalendar.startOf(534, new SkyblockDate(SkyblockDate.Season.SUMMER, 2));
        start();
        List<String> fired = new ArrayList<>();
        harness.services().triggers().listenAll((id, fields) -> {
            if (id.value().startsWith("event.")) fired.add(id.value() + " " + fields.get("event"));
        });
        office("Marina", new Election.Perk("Fishing Festival", ""), true);
        seconds(1);
        assertEquals(Optional.of(true), values.get(EventTimers.activeKey(SkyblockEvent.FISHING_FESTIVAL)));
        assertEquals(List.of(), fired);
        assertEquals(List.of(), harness.errors());
    }

    @Test
    void foxysExtraEventIsOnTheCard() {
        now = SkyblockCalendar.startOf(534, new SkyblockDate(SkyblockDate.Season.LATE_SUMMER, 22)).minusSeconds(200);
        start();
        assertTrue(values.get(EventTimers.secondsKey(SkyblockEvent.SPOOKY_FESTIVAL)).orElseThrow() > 3_600);
        office("Foxy", new Election.Perk("Extra Event", "Schedules an extra §6Spooky Festival §7event during the year."), false);
        seconds(1);
        assertEquals(Optional.of(199L), values.get(EventTimers.secondsKey(SkyblockEvent.SPOOKY_FESTIVAL)));
        assertEquals(Optional.empty(), values.get(EventTimers.secondsKey(SkyblockEvent.FISHING_FESTIVAL)));
        assertEquals(List.of(), harness.errors());
    }

    /** Harvest Feast runs for 31 hours: its row must not hide the Dark Auction all that time. */
    @Test
    void aLongEventGivesWayToTheNextShortOne() {
        now = SkyblockCalendar.startOf(534, new SkyblockDate(SkyblockDate.Season.EARLY_AUTUMN, 1)).plusSeconds(60);
        start();
        assertEquals(Optional.of(true), values.get(EventTimers.activeKey(SkyblockEvent.HARVEST_FEAST)));
        assertTrue(card().startsWith("Dark Auction Now\nHarvest Feast Now\nJacob's Contest in "), card());
        now = SkyblockCalendar.startOf(534, new SkyblockDate(SkyblockDate.Season.AUTUMN, 9)).minusSeconds(120);
        seconds(1);
        assertTrue(card().startsWith("Dark Auction in 1m 5"), card());
        assertTrue(card().contains("Harvest Feast Now"), card());
        assertEquals(List.of(), harness.errors());
    }

    /** Finnegan's Grand Feast fills the year, also before autumn: the feast must not lead the card for days. */
    @Test
    void theGrandFeastGivesWayBeforeAutumnToo() {
        now = SkyblockCalendar.startOf(534, new SkyblockDate(SkyblockDate.Season.SUMMER, 9)).minusSeconds(120);
        start();
        harness.election(Optional.of(new Election.Snapshot("Finnegan", "farming",
                List.of(new Election.Perk("Grand Feast", "")), Optional.empty(), Election.Term.at(now).year(), now,
                List.of(), false)));
        seconds(2);
        assertEquals(Optional.of(true), values.get(EventTimers.activeKey(SkyblockEvent.HARVEST_FEAST)));
        assertTrue(card().contains("Harvest Feast Now"), card());
        assertFalse(card().startsWith("Harvest Feast Now"), card());
        assertEquals(List.of(), harness.errors());
    }

    private String card() {
        var content = harness.hud().widget(Id.of("everyday.event_timers")).content();
        String opened = plain(content.apply(new ValueReader() {
            @Override public <T> Optional<T> get(ValueKey<T> key) {
                return key.equals(HudWidget.EXPANDED) ? Optional.of(key.type().cast(true)) : values.get(key);
            }

            @Override public Optional<Object> get(Id id) {
                return id.equals(HudWidget.EXPANDED.id()) ? Optional.of(true) : values.get(id);
            }
        }));
        assertEquals(opened.lines().findFirst(), plain(content.apply(values)).lines().findFirst(), "closed, it shows the first line");
        assertEquals(1, plain(content.apply(values)).lines().count(), "and makes no other");
        return opened;
    }

    @Test
    void theClockFollowsTheSidebarWhileItIsLive() {
        start();
        harness.accept(new Facts.Scoreboard(GameText.of("SKYBLOCK"),
                List.of(GameText.of("12/14/26 m1A"), GameText.of(" Late Winter 31st"), GameText.of(" 2:00pm"),
                        GameText.of("Purse: 1"))));
        seconds(1);
        assertEquals(Optional.of("2:00pm"), values.get(EventTimers.TIME), "the sidebar wins (#508)");
        assertTrue(values.get(EventTimers.DATE).orElseThrow().startsWith("Late Winter 31st, Year "),
                values.get(EventTimers.DATE).toString());
        String widget = plain(EventTimers.content(values, 1, event -> false));
        assertTrue(widget.endsWith("Late Winter 31st 2:00pm"), widget);

        seconds(30); // the sidebar stopped moving: left SkyBlock or no time line
        assertEquals(Optional.of(SkyblockCalendar.at(now).clock()), values.get(EventTimers.TIME));
        assertEquals(List.of(), harness.errors());
    }

    @Test
    void theSidebarDateTakesTheYearAcrossNewYear() {
        SkyblockCalendar.Time lastDay = SkyblockCalendar.at(SkyblockCalendar.startOf(531,
                new SkyblockDate(
                        SkyblockDate.Season.LATE_WINTER, 31)));
        assertEquals("Early Spring 1st, Year 532", EventTimers.dateText(lastDay, Optional.of(
                new SkyblockDate(
                        SkyblockDate.Season.EARLY_SPRING, 1))));
        SkyblockCalendar.Time firstDay = SkyblockCalendar.at(SkyblockCalendar.startOf(532,
                new SkyblockDate(
                        SkyblockDate.Season.EARLY_SPRING, 1)));
        assertEquals("Late Winter 31st, Year 531", EventTimers.dateText(firstDay, Optional.of(
                new SkyblockDate(
                        SkyblockDate.Season.LATE_WINTER, 31))));
        assertEquals(firstDay.dateText(), EventTimers.dateText(firstDay, Optional.empty()));
    }

    @Test
    void remindersFollowTheirSettings() {
        now = Instant.parse("2026-12-14T16:53:30Z");
        start();
        harness.kernel().services().get(Settings.class).set(EventTimers.REMIND, false);
        seconds(31);
        assertEquals(List.of(), harness.alerts());
    }

    /** A warp takes ten seconds and starts the feature again: what fell due meanwhile is still news. */
    @Test
    void aWarpOverTheReminderOrTheStartLosesNeither() {
        String profile = "00000000-0000-0000-0000-000000000001";
        now = Instant.parse("2026-12-14T16:53:30Z");
        start();
        remindOfEvents();
        List<Map<String, Object>> soon = new ArrayList<>();
        List<Map<String, Object>> started = new ArrayList<>();
        harness.services().triggers().listen(Id.of("event.starting_soon"), soon::add);
        harness.services().triggers().listen(Id.of("event.started"), started::add);
        seconds(25);
        now = now.plusSeconds(12);
        harness.warp("mini2", "mining_3", "Apple", profile);
        assertEquals(List.of("title Dark Auction in 53s", "sound PING"), harness.alerts());
        seconds(45);
        now = now.plusSeconds(12);
        harness.warp("mini3", "hub", "Apple", profile);
        assertEquals(1, started.stream().filter(e -> e.get("event").equals("dark_auction")).count());
        now = now.plusSeconds(12);
        harness.warp("mini4", "mining_3", "Apple", profile);
        assertEquals(1, soon.size());
        assertEquals(1, started.stream().filter(e -> e.get("event").equals("dark_auction")).count());
        assertEquals(2, harness.alerts().size());
    }

    /** After a longer break the moment has passed: joining is quiet. */
    @Test
    void anEventThatStartedWhileOfflineIsNoNews() {
        now = Instant.parse("2026-12-14T16:50:00Z");
        start();
        List<Map<String, Object>> started = new ArrayList<>();
        harness.services().triggers().listen(Id.of("event.started"), started::add);
        now = Instant.parse("2026-12-14T16:56:00Z");
        harness.warp("mini2", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        seconds(2);
        assertEquals(List.of(), started);
        assertEquals(List.of(), harness.alerts());
    }

    @Test
    void coinTrackerCountsPurseChangesPerProfile() {
        start();
        harness.accept(sidebar(1_000_000));
        harness.accept(sidebar(1_250_000));
        seconds(90);
        harness.accept(sidebar(1_200_000));
        assertEquals(Optional.of(200_000L), values.get(CoinTracker.SESSION));
        // Live capture 2027-01-01: 50,000 coins after 50 seconds read "3.5M/h".
        assertEquals(0L, values.get(CoinTracker.PER_HOUR).orElseThrow());
        assertEquals("[sbu:coin] Purse gain +200k", plain(CoinTracker.content(values)));
        for (int i = 0; i < 5; i++) {
            seconds(120);
            harness.accept(sidebar(1_200_001 + i));
        }
        long rate = values.get(CoinTracker.PER_HOUR).orElseThrow();
        assertTrue(rate > 900_000 && rate < 1_200_000, "200k in 11 and a half minutes: " + rate);
        assertEquals("[sbu:coin] Purse/h 1M\nPurse gain +200k", plain(CoinTracker.content(values)));
    }

    @Test
    void aPauseStopsCoinsUntilThePlayerGoesOnAlsoAcrossAWarp() {
        start();
        harness.warp("mini1", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        var trackers = harness.services().trackers();
        harness.accept(sidebar(1_000_000));
        harness.accept(sidebar(1_250_000));
        assertEquals(Optional.of(false), values.get(TrackerPause.PAUSED));
        assertEquals("", plain(TrackerPause.content(values)));
        var key = new io.github.maltenn.skyblockultimate.api.command.FeatureKeyPressed(Id.of(TrackerPause.ID));
        harness.kernel().events().post(key);
        assertTrue(trackers.paused());
        assertEquals("Trackers Paused", plain(TrackerPause.content(values)));
        harness.accept(sidebar(1_900_000));
        assertEquals(Optional.of(250_000L), values.get(CoinTracker.SESSION));
        harness.warp("mini2", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        seconds(2);
        assertEquals(Optional.of(true), values.get(TrackerPause.PAUSED));
        harness.kernel().events().post(key);
        assertEquals(Optional.of(false), values.get(TrackerPause.PAUSED));
        long before = values.get(CoinTracker.SESSION).orElseThrow();
        harness.accept(sidebar(2_000_000));
        harness.accept(sidebar(2_100_000));
        assertEquals(before + 100_000L, values.get(CoinTracker.SESSION).orElseThrow(), "the pause's coins stay out");
    }

    @Test
    void skillTrackerReadsTheActionBarOncePerGain() {
        start();
        List<Map<String, Object>> fired = new ArrayList<>();
        harness.services().triggers().listen(Id.of("skill.xp_gained"), fired::add);
        String bar = "5,580/5,205     +12.5 Farming (1,000/50,000)     747/747 400";
        harness.accept(actionBar(bar));
        harness.accept(actionBar(bar)); // Hypixel repeats the bar
        seconds(60);
        harness.accept(actionBar("5,580/5,205     +12.5 Farming (1,012.5/50,000)     747/747"));

        assertEquals(2, fired.size());
        assertEquals(Optional.of("Farming"), values.get(SkillTracker.LAST));
        assertEquals(Optional.of(25L), values.get(SkillTracker.SESSION));
        assertEquals(Optional.of(5_580L), values.get(SkyblockValues.HEALTH));
        assertEquals(Optional.of(0L), values.get(SkyblockValues.OVERFLOW_MANA));
        assertTrue(values.get(SkillTracker.NEXT_LEVEL).isPresent(), "remaining XP is known from the fraction");
        assertEquals(Optional.of(48_988L), values.get(SkillTracker.XP_LEFT));
        assertEquals(Optional.of(3_919L), values.get(SkillTracker.ACTIONS_LEFT));
        String card = plain(SkillTracker.content(values));
        assertTrue(card.startsWith("[minecraft:golden_hoe] Farming "), card);
        assertTrue(card.contains("XP/h 1.5k\nNext level in "), card);
        assertTrue(card.endsWith("\nSession XP +25"), card);
    }

    @Test
    void rareDropsShowATitleFromTheChosenRarity() {
        start();
        // The collection log's own new-slot cue is tested in CollectionLogTest.
        harness.kernel().settings().set(CollectionLog.SOUND, "none");
        harness.accept(new Facts.Chat(GameText.of("RARE DROP! Enchanted Ender Pearl (+120% ✯ Magic Find)"), false));
        assertEquals(List.of(), harness.alerts(), "plain rare drops are below the default level");
        harness.accept(new Facts.Chat(GameText.of("CRAZY RARE DROP! Judgement Core"), false));
        assertEquals(List.of("sound RARE"), harness.alerts(), "the collection log is about to show it");
        harness.ticks(10);
        assertEquals(List.of("sound RARE", "title Judgement Core"), harness.alerts(), "nothing draws its banner here");
    }

    @Test
    void customWidgetsCanUseTheseValues() {
        start();
        harness.accept(sidebar(5_000_000));
        harness.accept(sidebar(6_000_000));
        var content = harness.services().custom();
        content.putWidget(new io.github.maltenn.skyblockultimate.core.custom.CustomContent.CustomWidget("coins",
                List.of(io.github.maltenn.skyblockultimate.core.custom.Template.parse(
                        "Made {coins.session:short}, DA in {event.dark_auction.seconds:time}")),
                Optional.empty()));
        assertEquals("Made 1M, DA in 5s", plain(io.github.maltenn.skyblockultimate.core.custom.CustomContent.content(
                content.widgets().getFirst(), values)));
    }

    @Test
    void chatFilterCategoriesHideOnlyWhenSwitchedOn() {
        start();
        var filter = harness.services().chatFilter();
        assertEquals(io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision.KEEP, filter.decide("Warping..."));
        Settings settings = harness.kernel().services().get(Settings.class);
        settings.set(ChatFilters.WARPING_ON, true);
        settings.set(ChatFilters.ABILITY_DAMAGE_ON, true);
        assertTrue(filter.decide("Warping...").hide());
        assertTrue(filter.decide("Sending to server mini123A...").hide());
        assertTrue(filter.decide("Your Implosion hit 3 enemies for 1,234,567.8 damage.").hide());
        assertTrue(filter.decide("RARE DROP! (Scythe Blade)").keeps());
        for (ChatFilters.Category category : ChatFilters.CATEGORIES) {
            for (var pattern : category.patterns()) {
                for (String example : pattern.examples()) {
                    assertTrue(pattern.compiled().matcher(example).matches(), example);
                }
            }
        }
    }

    @Test
    void rulesHideAndReplaceChatLines() {
        start();
        var custom = harness.services().custom();
        custom.putRule(io.github.maltenn.skyblockultimate.core.custom.RuleSpec.parse("quiet", "chat \"Bazaar!\" do hide"));
        custom.putRule(io.github.maltenn.skyblockultimate.core.custom.RuleSpec.parse("short",
                "matches \"^You caught a (?<fish>.+)!$\" do replace \"Fish: {fish}\" sound ping"));
        var filter = harness.services().chatFilter();
        assertTrue(filter.decide("[Bazaar!] Your order was filled").hide());
        assertEquals(Optional.of("Fish: Moldfin"), filter.decide("You caught a Moldfin!").replacement());
        harness.accept(new Facts.Chat(GameText.of("You caught a Moldfin!"), false));
        assertEquals(List.of("sound PING"), harness.alerts(), "the rule's other actions still run");
    }

    @Test
    void coinTrackerCountsTheFirstSaleAfterAWarp() {
        start();
        harness.warp("mini2", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        harness.accept(sidebar(1_000_000));
        harness.accept(sidebar(6_000_000));
        assertEquals(Optional.of(5_000_000L), values.get(CoinTracker.SESSION));
        // Another profile on the same connection brings its own purse, which nobody earned.
        harness.accept(new Facts.Chat(GameText.of("You are playing on profile: Banana"), false));
        harness.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-000000000002"), false));
        harness.accept(sidebar(40_000_000));
        assertEquals(0L, Math.round(harness.services().trackers().tracker(CoinTracker.TRACKER).total(CoinTracker.NET)));
    }

    @Test
    void moreReminderTimesPerEvent() {
        now = Instant.parse("2026-12-14T16:44:30Z"); // the Dark Auction starts at 16:55
        start();
        remindOfEvents();
        var settings = harness.kernel().services().get(Settings.class);
        settings.set(EventTimers.REMIND_EARLIER, "2h; dark auction 10m, 5m");
        seconds(31);
        assertEquals(List.of("title Dark Auction in 10m", "sound PING"), harness.alerts());
        assertEquals(List.of(), harness.newsInChat(), "turned on by name: a card, also while small notices are off");
        assertTrue(values.get(Id.of("sbu.alert.toast_0")).orElseThrow().toString().contains("Dark Auction in 10m"));
        seconds(290);
        assertEquals(2, harness.alerts().size());
        harness.warp("mini2", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        seconds(10);
        assertEquals(4, harness.alerts().size(), harness.alerts().toString());
        seconds(300);
        assertEquals(6, harness.alerts().size(), "the usual one still comes");
    }

    @Test
    void moreReminderTimesAreReadPerEvent() {
        var leads = new EventLeads("10m 30m; zoo 1h; nonsense 5m; jacob's");
        assertEquals(1800, leads.reached(SkyblockEvent.DARK_AUCTION, 1799));
        assertEquals(600, leads.reached(SkyblockEvent.DARK_AUCTION, 600));
        assertEquals(-1, leads.reached(SkyblockEvent.DARK_AUCTION, 1801));
        assertEquals(3600, leads.reached(SkyblockEvent.TRAVELING_ZOO, 20));
        assertEquals(-1, leads.reached(SkyblockEvent.JACOBS_CONTEST, 20), "a name without a time is none");
        var twice = new EventLeads("dark auction 5m; dark auction 30m");
        assertEquals(1800, twice.reached(SkyblockEvent.DARK_AUCTION, 1700), "the first entry must not be lost, nor the second");
        assertEquals(300, twice.reached(SkyblockEvent.DARK_AUCTION, 299));
    }
}
