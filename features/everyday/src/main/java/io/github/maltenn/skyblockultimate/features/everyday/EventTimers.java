package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.OneVoice;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Election;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.time.SkyblockEvent;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * The SkyBlock clock and countdowns to scheduled events (roadmap A2), computed from real time, so
 * they need no game text at all. The clock prefers the sidebar's own date and time while the
 * sidebar keeps them current (#508: Hypixel's mark can run a little ahead of the arithmetic, so a
 * computed {@code 1:50pm} stood beside the sidebar's {@code 2:00pm}); without a sidebar it falls
 * back to the calculation. Publishes {@code clock.date}, {@code clock.time} and, per event,
 * {@code event.<id>.seconds} (until it starts; 0 while it runs) and {@code event.<id>.active}, so
 * custom widgets and rules can use them. Reminds the player shortly before the events they turned on start and
 * fires the triggers {@code event.starting_soon} and {@code event.started}.
 */
@RegisterFeature(id = "everyday.event_timers")
public final class EventTimers implements Feature {
    public static final ValueKey<String> DATE = ValueKey.of("clock.date", String.class);
    public static final ValueKey<String> TIME = ValueKey.of("clock.time", String.class);
    public static final Setting<Long> SHOWN = Setting.wholeNumber("everyday.event_timers.shown", 5, 1, 9);
    public static final Setting<Boolean> REMIND = Setting.toggle("everyday.event_timers.remind", true);
    public static final Setting<Long> REMIND_SECONDS =
            Setting.wholeNumber("everyday.event_timers.remind_seconds", 60, 10, 600);
    /** Extra times to remind, for all reminded events or per event. See {@link EventLeads}. */
    public static final Setting<String> REMIND_EARLIER =
            Setting.text("everyday.event_timers.remind_earlier", "").more().onlyIf(REMIND);
    /**
     * Round 4 (Marc: things appear only when they are happening): the clock card shows from this
     * many minutes before a reminded event starts until this many minutes after; pin it in the
     * editor to keep it.
     */
    public static final Setting<Long> SOON_MINUTES = Setting.wholeNumber("everyday.event_timers.soon_minutes", 5, 0, 30);
    /** One switch per event, all off: nobody is reminded of an event without asking for it (Marc, 2026-12-28). Each is its own public field, because only those are listed on the settings screen. */
    public static final Setting<Boolean> REMIND_DARK_AUCTION = remind(SkyblockEvent.DARK_AUCTION).main();
    public static final Setting<Boolean> REMIND_JACOBS_CONTEST = remind(SkyblockEvent.JACOBS_CONTEST).main();
    public static final Setting<Boolean> REMIND_SPOOKY_FESTIVAL = remind(SkyblockEvent.SPOOKY_FESTIVAL).main();
    public static final Setting<Boolean> REMIND_HOPPITYS_HUNT = remind(SkyblockEvent.HOPPITYS_HUNT).main();
    public static final Setting<Boolean> REMIND_FISHING_FESTIVAL = remind(SkyblockEvent.FISHING_FESTIVAL).more();
    public static final Setting<Boolean> REMIND_TRAVELING_ZOO = remind(SkyblockEvent.TRAVELING_ZOO).more();
    public static final Setting<Boolean> REMIND_JERRYS_WORKSHOP = remind(SkyblockEvent.JERRYS_WORKSHOP).more();
    public static final Setting<Boolean> REMIND_SEASON_OF_JERRY = remind(SkyblockEvent.SEASON_OF_JERRY).more();
    public static final Setting<Boolean> REMIND_NEW_YEAR = remind(SkyblockEvent.NEW_YEAR).more();
    public static final Setting<Boolean> REMIND_ELECTION_OPENS = remind(SkyblockEvent.ELECTION_OPENS).more();
    public static final Setting<Boolean> REMIND_ELECTION_OVER = remind(SkyblockEvent.ELECTION_OVER).more();
    public static final Setting<Boolean> REMIND_HARVEST_FEAST = remind(SkyblockEvent.HARVEST_FEAST).more();
    public static final Setting<Boolean> REMIND_YEAR_OF_THE_SEAL = remind(SkyblockEvent.YEAR_OF_THE_SEAL).more();
    public static final Setting<Boolean> REMIND_YEAR_OF_THE_WITCH = remind(SkyblockEvent.YEAR_OF_THE_WITCH).more();
    public static final Setting<Boolean> REMIND_YEAR_OF_THE_PIG = remind(SkyblockEvent.YEAR_OF_THE_PIG).more();
    /** Names Oringo's Legendary pet on the card, in the reminder and on the calendar pages. */
    public static final Setting<Boolean> ZOO_PET = Setting.toggle("everyday.event_timers.zoo_pet", true);
    /** The Legendary pet of the running or next Traveling Zoo. */
    public static final ValueKey<String> ZOO_PET_NAME = ValueKey.of("event.traveling_zoo.pet", String.class);
    /** Finnegan's perk: the feast runs all year, whatever the calendar says. */
    private static final ValueKey<Boolean> GRAND_FEAST = ValueKey.of("mayor.perk.grand_feast.active", Boolean.class);
    /** The first line of the card, which is all it shows until it is opened. */
    static final ValueKey<SkyblockEvent> NEXT = ValueKey.of("clock.next_event", SkyblockEvent.class);
    static final Id STARTING_SOON = Id.of("event.starting_soon");
    static final Id STARTED = Id.of("event.started");

    private static final Map<SkyblockEvent, ValueKey<Long>> SECONDS = new EnumMap<>(SkyblockEvent.class);
    private static final Map<SkyblockEvent, ValueKey<Boolean>> ACTIVE = new EnumMap<>(SkyblockEvent.class);
    private static final Map<SkyblockEvent, Setting<Boolean>> REMIND_EVENT = new EnumMap<>(SkyblockEvent.class);

    static {
        for (SkyblockEvent event : SkyblockEvent.values()) {
            SECONDS.put(event, ValueKey.of("event." + event.id() + ".seconds", Long.class));
            ACTIVE.put(event, ValueKey.of("event." + event.id() + ".active", Boolean.class));
            REMIND_EVENT.put(event, remind(event));
        }
    }

    private static Setting<Boolean> remind(SkyblockEvent event) {
        return Setting.toggle("everyday.event_timers.remind." + event.id(), false).onlyIf(REMIND);
    }

    private static final List<SkyblockEvent> EVENTS = List.of(SkyblockEvent.values());

    static final Setting<Boolean> ENABLED = Setting.toggle("everyday.event_timers.enabled", true);
    /** A gap this short is a warp: what fell due in it is still news. After a longer one it is not. */
    private static final Duration WARP = Duration.ofMinutes(1);

    /** What was announced. Kept over a warp, which starts the feature again. */
    private static final class Announced {
        final Map<SkyblockEvent, Instant> remindedFor = new EnumMap<>(SkyblockEvent.class);
        final Map<SkyblockEvent, EventLeads.Told> earlier = new EnumMap<>(SkyblockEvent.class);
        final Map<SkyblockEvent, Instant> startedFor = new EnumMap<>(SkyblockEvent.class);
        Instant checked = Instant.MIN;
    }

    private static final AcrossWarps<Announced> ANNOUNCED = new AcrossWarps<>(Announced::new);

    private Announced announced;
    private EventLeads leads = new EventLeads("");
    /** The window each event is in or waits for. It holds until it ends, so it is worked out only then. */
    private final Map<SkyblockEvent, SkyblockEvent.Window> windows = new EnumMap<>(SkyblockEvent.class);
    private Instant windowsAt = Instant.MAX;
    /** What {@link #windows} was worked out from: festivals depend on who is in office. */
    private Optional<Election.Snapshot> office = Optional.empty();
    private boolean primed;
    /** The sidebar time last seen and when it last changed, to tell a live sidebar from a stale value. */
    private String sidebarTime;
    private Instant sidebarTimeSince = Instant.MIN;

    /**
     * How long a sidebar time may stay unchanged and still count as live. The sidebar moves every
     * ten SkyBlock minutes (about 8.3 real seconds); three missed marks means it is gone (left
     * SkyBlock, or a sidebar without the time line).
     */
    static final Duration SIDEBAR_FRESH = Duration.ofSeconds(25);

    /** Countdown for one event, as {@link #describe} shows it. */
    public static ValueKey<Long> secondsKey(SkyblockEvent event) {
        return SECONDS.get(event);
    }

    public static ValueKey<Boolean> activeKey(SkyblockEvent event) {
        return ACTIVE.get(event);
    }

    @Override
    public void activate(FeatureContext context) {
        MayorPerks.READING.join(context);
        sidebarTime = null;
        sidebarTimeSince = Instant.MIN;
        windows.clear();
        InstantSource clock = context.service(InstantSource.class);
        Values values = context.service(Values.class);
        Settings settings = context.service(Settings.class);
        announced = ANNOUNCED.of(values);
        Instant start = clock.instant();
        primed = !start.isBefore(announced.checked) && start.minus(WARP).isBefore(announced.checked);
        context.own(() -> {
            if (!settings.get(ENABLED)) ANNOUNCED.forget(values);
        });
        Alerts alerts = context.service(Alerts.class);
        OneVoice voice = OneVoice.of(context);
        Triggers triggers = context.service(Triggers.class);
        Election election = context.service(Election.class);
        office = election.snapshot();
        leads = new EventLeads(settings.get(REMIND_EARLIER));
        context.own(settings.onChange(REMIND_EARLIER, text -> {
            leads = new EventLeads(text);
            announced.earlier.clear();
        }));

        ValuePublisher<String> date = context.own(values.publish(DATE));
        ValuePublisher<String> time = context.own(values.publish(TIME));
        Map<SkyblockEvent, ValuePublisher<Long>> seconds = new EnumMap<>(SkyblockEvent.class);
        Map<SkyblockEvent, ValuePublisher<Boolean>> active = new EnumMap<>(SkyblockEvent.class);
        for (SkyblockEvent event : SkyblockEvent.values()) {
            seconds.put(event, context.own(values.publish(SECONDS.get(event))));
            active.put(event, context.own(values.publish(ACTIVE.get(event))));
        }

        ValuePublisher<SkyblockEvent> next = context.own(values.publish(NEXT));
        ValuePublisher<String> zooPet = context.own(values.publish(ZOO_PET_NAME));
        Prices prices = context.service(Prices.class);
        CalendarNotes.add(context, (menu, item) -> settings.get(ZOO_PET)
                ? ZooPet.lines(menu, item, clock.instant(), prices) : List.of());

        Runnable update = () -> {
            Instant now = clock.instant();
            SkyblockCalendar.Time sb = SkyblockCalendar.at(now);
            Optional<String> shownTime = values.get(SkyblockValues.TIME);
            if (shownTime.isPresent() && !shownTime.get().equals(sidebarTime)) {
                sidebarTime = shownTime.get();
                sidebarTimeSince = now;
            }
            boolean live = shownTime.isPresent()
                    && Duration.between(sidebarTimeSince, now).compareTo(SIDEBAR_FRESH) <= 0;
            date.set(live ? dateText(sb, values.get(SkyblockValues.DATE)) : sb.dateText());
            time.set(live ? shownTime.get() : sb.clock());
            if (now.isBefore(windowsAt)) {
                windows.clear(); // the PC clock was set back
            }
            windowsAt = now;
            boolean learned = !office.equals(election.snapshot());
            if (learned) {
                office = election.snapshot();
            }
            SkyblockEvent soonest = null;
            long least = Long.MAX_VALUE;
            for (SkyblockEvent event : EVENTS) {
                SkyblockEvent.Window window = windows.get(event);
                boolean fresh = false;
                if (window == null || learned || !now.isBefore(window.end())) {
                    SkyblockEvent.Window before = window;
                    window = election.window(event, now).orElse(null);
                    // News about the mayor is no news about an event that already runs.
                    fresh = learned && !Objects.equals(before, window);
                    windows.put(event, window);
                }
                if (window == null) {
                    seconds.get(event).clear();
                    active.get(event).set(false);
                    continue;
                }
                if (event == SkyblockEvent.TRAVELING_ZOO) {
                    if (settings.get(ZOO_PET)) {
                        zooPet.set(ZooPet.at(window.start()).label);
                    } else {
                        zooPet.clear();
                    }
                }
                if (event == SkyblockEvent.HARVEST_FEAST && values.get(GRAND_FEAST).orElse(false)) {
                    seconds.get(event).set(0L);
                    active.get(event).set(true);
                    long order = order(event, 0, now, settings);
                    if (order < least) {
                        least = order;
                        soonest = event;
                    }
                    continue;
                }
                boolean running = window.isActive(now);
                long left = running ? 0 : Math.floorDiv(window.start().toEpochMilli() - now.toEpochMilli(), 1_000L);
                seconds.get(event).set(left);
                active.get(event).set(running);
                long order = order(event, left, now, settings);
                if (order < least && AuctionEntry.open(event, values)) {
                    least = order;
                    soonest = event;
                }
                remind(event, window, left, running, primed && !fresh, settings, alerts, voice, triggers, values);
            }
            if (soonest == null) next.clear();
            else next.set(soonest);
            primed = true;
            announced.checked = now;
        };
        update.run();
        context.scheduler().every(20, update);

        context.own(context.service(Hud.class).add(HudWidget.builder("everyday.event_timers").hiddenByDefault()
                .name("hud.everyday.event_timers")
                .placement(Placement.screen(Anchor.TOP_LEFT, 8, 8))
                // Round 4: When active like every card; it shows around a reminded event, or pinned.
                .show(Show.WHEN_ACTIVE)
                .happening(reader -> soon(clock.instant(), settings, windows,
                        reader.get(GRAND_FEAST).orElse(false), AuctionEntry.open(SkyblockEvent.DARK_AUCTION, reader)))
                .rows(1) // the next event; the rest wait for the details key (round 3)
                .content(reader -> {
                    // Closed, it draws one line, and this runs every second: no other line is made then.
                    var first = reader.get(HudWidget.EXPANDED).orElse(false) || reader.get(HudWidget.HOVERED).orElse(false)
                            ? Optional.<SkyblockEvent>empty() : reader.get(NEXT);
                    return first.isPresent() ? Ui.card(describe(first.get(), reader))
                            : content(reader, (int) (long) settings.get(SHOWN),
                                    event -> settled(event, clock.instant(), settings));
                })
                .preview(NEXT, SkyblockEvent.JACOBS_CONTEST)
                .preview(DATE, "Late Winter 14th, Year 531")
                .preview(TIME, "8:50am")
                .preview(SECONDS.get(SkyblockEvent.DARK_AUCTION), 760L)
                .preview(ACTIVE.get(SkyblockEvent.DARK_AUCTION), false)
                .preview(SECONDS.get(SkyblockEvent.JACOBS_CONTEST), 0L)
                .preview(ACTIVE.get(SkyblockEvent.JACOBS_CONTEST), true)
                .preview(SECONDS.get(SkyblockEvent.SPOOKY_FESTIVAL), 93_600L)
                .preview(ACTIVE.get(SkyblockEvent.SPOOKY_FESTIVAL), false)
                .build()));
    }

    /**
     * True from {@link #SOON_MINUTES} before a reminded event starts until as long after (round 4).
     * The card's countdowns change every second, so the HUD asks again every second.
     */
    static boolean soon(Instant now, Settings settings, Map<SkyblockEvent, SkyblockEvent.Window> windows,
                        boolean grandFeast, boolean darkAuction) {
        long window = settings.get(SOON_MINUTES) * 60;
        if (window <= 0 || !settings.get(REMIND)) {
            return false;
        }
        for (SkyblockEvent event : EVENTS) {
            // Autumn starts nothing new while Finnegan's feast fills the year.
            if (!settings.get(REMIND_EVENT.get(event)) || grandFeast && event == SkyblockEvent.HARVEST_FEAST
                    || !darkAuction && event == SkyblockEvent.DARK_AUCTION) {
                continue;
            }
            SkyblockEvent.Window w = windows.get(event);
            if (w == null) {
                continue;
            }
            long toStart = Math.floorDiv(w.start().toEpochMilli() - now.toEpochMilli(), 1_000L);
            if (toStart >= 0 ? toStart <= window : -toStart <= window && w.isActive(now)) {
                return true;
            }
        }
        return false;
    }

    private void remind(SkyblockEvent event, SkyblockEvent.Window window, long left, boolean running,
                        boolean primed, Settings settings, Alerts alerts, OneVoice voice, Triggers triggers, ValueReader reader) {
        if (running) {
            Instant previous = announced.startedFor.put(event, window.start());
            if (primed && !window.start().equals(previous)) {
                triggers.fire(STARTED, Map.of("event", event.id(), "name", event.displayName()));
            }
            return;
        }
        long lead = leads.reached(event, left);
        var told = announced.earlier.get(event);
        boolean earlier = lead >= 0 && (told == null || !told.start().equals(window.start()) || lead < told.lead());
        if (earlier) announced.earlier.put(event, new EventLeads.Told(window.start(), lead));
        if (left > settings.get(REMIND_SECONDS) || window.start().equals(announced.remindedFor.get(event))) {
            // A time that only just passed: joining ten minutes before an event is no reason to say thirty.
            if (earlier && primed && lead - left < 30) notice(event, window, left, settings, alerts, voice, reader);
            return;
        }
        announced.remindedFor.put(event, window.start());
        // Not on the first update after joining, when the moment to remind may already be past.
        if (!primed) {
            return;
        }
        triggers.fire(STARTING_SOON, Map.of("event", event.id(), "name", event.displayName(), "seconds", left));
        // The Garden's contest alert comes earlier and names the crops, and it knows which crops
        // the player does not want to hear of. A time the player typed is said all the same.
        if (event == SkyblockEvent.JACOBS_CONTEST && (voice.told(OneVoice.CONTEST_SOON, Duration.ofMinutes(10))
                || voice.told(OneVoice.CONTEST_UNWANTED, Duration.ofMinutes(10)))) return;
        notice(event, window, left, settings, alerts, voice, reader);
    }

    private static void notice(SkyblockEvent event, SkyblockEvent.Window window, long left, Settings settings, Alerts alerts,
                               OneVoice voice, ValueReader reader) {
        if (settings.get(REMIND) && settings.get(REMIND_EVENT.get(event)) && AuctionEntry.open(event, reader)) {
            String name = event == SkyblockEvent.TRAVELING_ZOO && settings.get(ZOO_PET)
                    ? zooName(ZooPet.at(window.start()).label) : AuctionEntry.errand(event, left, reader);
            alerts.notice(icon(event), name + " in " + SkyblockCalendar.countdown(Duration.ofSeconds(left)), 3);
            alerts.sound(Alerts.Sound.PING);
            // The cake counter would send the player to the Baker a minute later.
            if (AuctionEntry.cake(event, reader)) voice.tell(OneVoice.NEW_YEAR_CAKE);
        }
    }

    /** The item the game's own calendar shows for the event. */
    private static String icon(SkyblockEvent event) {
        return switch (event) {
            case JACOBS_CONTEST -> "minecraft:wheat";
            case DARK_AUCTION -> "minecraft:nether_brick";
            case SPOOKY_FESTIVAL -> "minecraft:jack_o_lantern";
            case SEASON_OF_JERRY, JERRYS_WORKSHOP -> "minecraft:snowball";
            case ELECTION_OPENS, ELECTION_OVER -> "minecraft:jukebox";
            case HOPPITYS_HUNT -> "PET:RABBIT";
            case HARVEST_FEAST -> "minecraft:golden_hoe";
            case FISHING_FESTIVAL -> "minecraft:fishing_rod";
            case TRAVELING_ZOO -> "PET:ELEPHANT";
            case NEW_YEAR -> "minecraft:cake";
            default -> "minecraft:clock";
        };
    }

    /** Whether a long event started longer ago than the card stays open for it, or runs outside its dates (Grand Feast). */
    private static boolean settled(SkyblockEvent event, Instant now, Settings settings) {
        SkyblockEvent.Window window = event.current(now);
        return event.isLong() && (!window.isActive(now)
                || Duration.between(window.start(), now).toMinutes() >= settings.get(SOON_MINUTES));
    }

    /** Where an event stands on the card: a season that has run for a while gives way to whatever starts within the hour. */
    private static long order(SkyblockEvent event, long left, Instant now, Settings settings) {
        return left == 0 && event.isLong() && settled(event, now, settings) ? 3_600 : left;
    }

    /**
     * The clock card: no title (its rows name themselves), the next events, soonest first. The HUD
     * shows the next two; the details key and the editor show more, then the SkyBlock date and
     * time, which the sidebar already shows (density first).
     */
    static Element content(ValueReader reader, int shown, Predicate<SkyblockEvent> settled) {
        List<Element> lines = new ArrayList<>();
        String date = shortDate(reader.get(DATE).orElse(""));
        String time = reader.get(TIME).orElse("");
        // Each value is read once: this runs every second the card is up (docs/own-cost.md).
        long[] left = new long[EVENTS.size()];
        long[] order = new long[EVENTS.size()];
        for (int i = 0; i < left.length; i++) {
            SkyblockEvent event = EVENTS.get(i);
            left[i] = AuctionEntry.open(event, reader) ? reader.get(SECONDS.get(event)).orElse(-1L) : -1;
            // A season that has run for a while gives way to whatever starts within the hour.
            order[i] = left[i] < 0 ? Long.MAX_VALUE
                    : left[i] == 0 && event.isLong() && settled.test(event) ? 3_600 : left[i];
        }
        for (int row = 0; row < shown; row++) {
            int next = -1;
            for (int i = 0; i < order.length; i++) {
                if (order[i] < (next < 0 ? Long.MAX_VALUE : order[next])) {
                    next = i;
                }
            }
            if (next < 0) {
                break;
            }
            order[next] = Long.MAX_VALUE;
            lines.add(describe(EVENTS.get(next), reader));
        }
        if (!date.isEmpty() || !time.isEmpty()) {
            lines.add(Ui.row(date, time));
        }
        if (lines.isEmpty()) {
            return Element.EMPTY;
        }
        return Ui.card(lines.toArray(Element[]::new));
    }

    /**
     * The date text with the sidebar's day when it has one. The sidebar shows no year, so the year
     * comes from the calculation, moved by one when the two straddle New Year.
     */
    static String dateText(SkyblockCalendar.Time computed, Optional<SkyblockDate> sidebar) {
        if (sidebar.isEmpty()) {
            return computed.dateText();
        }
        SkyblockDate shown = sidebar.get();
        int year = computed.year();
        int gap = shown.dayOfYear() - computed.date().dayOfYear();
        if (gap > SkyblockCalendar.DAYS_PER_YEAR / 2) {
            year -= 1;
        } else if (gap < -SkyblockCalendar.DAYS_PER_YEAR / 2) {
            year += 1;
        }
        return new SkyblockCalendar.Time(Math.max(1, year), shown, 0, 0).dateText();
    }

    /** {@code Late Winter 14th, Year 531} as {@code Late Winter 14th}: the year never matters at a glance. */
    static String shortDate(String date) {
        int comma = date.indexOf(", Year");
        return comma > 0 ? date.substring(0, comma) : date;
    }

    static Element describe(SkyblockEvent event, ValueReader reader) {
        boolean running = reader.get(ACTIVE.get(event)).orElse(false);
        long left = reader.get(SECONDS.get(event)).orElse(0L);
        String name = event == SkyblockEvent.TRAVELING_ZOO
                ? reader.get(ZOO_PET_NAME).map(EventTimers::zooName).orElse(event.displayName())
                : running ? event.displayName() : AuctionEntry.name(event, left, reader);
        return running ? Ui.row(name, "Now", Tone.SUCCESS)
                : Ui.row(name, "in " + SkyblockCalendar.countdown(Duration.ofSeconds(left)));
    }

    /** Whether the player turned on the reminder for this event. */
    static boolean chosen(SkyblockEvent event, Settings settings) {
        return settings.get(REMIND) && settings.get(REMIND_EVENT.get(event));
    }

    /** What a reminder calls an event that has not started. */
    static String called(SkyblockEvent event, long left, ValueReader reader) {
        return event == SkyblockEvent.TRAVELING_ZOO
                ? reader.get(ZOO_PET_NAME).map(EventTimers::zooName).orElse(event.displayName())
                : AuctionEntry.errand(event, left, reader);
    }

    private static String zooName(String pet) {
        return "Zoo · " + pet;
    }
}
