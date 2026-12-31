package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.feature.Told;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.Sidebar;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * SkyHanni supplies the King rotation and Cult days, docs/game the Gourmand thresholds.
 * The clock determines King and Cult timing. Chat and sidebar only confirm game progress.
 */
@RegisterFeature(id = "mining.dailies")
public final class MiningDailies implements Feature {
    private static final String ID = "mining.dailies";
    static final long PERSONAL_MINIMUM = 10; // Source: docs/game/mining.md, Mithril Gourmand
    /** Fewer tickets than this pay nothing. Source: docs/game/guides/commissions.md, Raffle. */
    static final long RAFFLE_MINIMUM = 10;
    /** The reminder comes with this many seconds left. */
    static final long RAFFLE_ENDING = 30;
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> KING_REMIND = Setting.toggle(ID + ".king_remind", true);
    public static final Setting<Long> CULT_REMIND_SECONDS = Setting.wholeNumber(ID + ".cult_remind_seconds", 0, 0, 600);
    public static final Setting<Boolean> CULT_ANYWHERE = Setting.toggle(ID + ".cult_anywhere", false);
    public static final Setting<Long> CULT_HUD_MINUTES = Setting.wholeNumber(ID + ".cult_hud_minutes", 0, 0, 60);
    public static final Setting<Boolean> DON = Setting.toggle(ID + ".don", true);
    public static final Setting<Boolean> RAFFLE = Setting.toggle(ID + ".raffle", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", false);

    public static final ValueKey<String> KING_TODAY = ValueKey.of("mining.king_today", String.class);
    public static final ValueKey<Boolean> KING_MET_TODAY = ValueKey.of("mining.king_met_today", Boolean.class);
    public static final ValueKey<Long> KING_LEFT = ValueKey.of("mining.king_left_seconds", Long.class);
    public static final ValueKey<String> KING_NEXT_MISSING = ValueKey.of("mining.king_next_missing", String.class);
    public static final ValueKey<Long> KING_NEXT_MISSING_SECONDS = ValueKey.of("mining.king_next_missing_seconds", Long.class);
    public static final ValueKey<Long> KINGS_MET = ValueKey.of("mining.kings_met", Long.class);
    public static final ValueKey<Boolean> KING_TALISMAN = ValueKey.of("mining.king_talisman", Boolean.class);
    public static final ValueKey<Boolean> KING_SHOW = ValueKey.of("mining.king_show", Boolean.class);
    public static final ValueKey<Boolean> CULT_ACTIVE = ValueKey.of("mining.cult_active", Boolean.class);
    public static final ValueKey<Long> CULT_SECONDS = ValueKey.of("mining.cult_seconds", Long.class);
    public static final ValueKey<Long> CULT_MEETINGS = ValueKey.of("mining.cult_meetings", Long.class);
    public static final ValueKey<Boolean> CULT_SHOW = ValueKey.of("mining.cult_show", Boolean.class);
    public static final ValueKey<Long> GOURMAND_LEFT = ValueKey.of("mining.gourmand_left", Long.class);
    public static final ValueKey<Long> GOURMAND_YOURS = ValueKey.of("mining.gourmand_yours", Long.class);
    public static final ValueKey<Long> GOURMAND_CARRIED = ValueKey.of("mining.gourmand_carried", Long.class);
    public static final ValueKey<Boolean> GOURMAND_SHOW = ValueKey.of("mining.gourmand_show", Boolean.class);

    /** Tickets handed in during the running Raffle, once the sidebar says so. */
    public static final ValueKey<Long> RAFFLE_TICKETS = ValueKey.of("mining.raffle_tickets", Long.class);
    public static final ValueKey<Boolean> RAFFLE_SHOW = ValueKey.of("mining.raffle_show", Boolean.class);

    private static final Told TOLD = new Told(Duration.ofMinutes(10));
    private Told.News news;
    private SkyblockState game;
    private boolean raffleWarned;
    private ValuePublisher<Long> raffleTickets;
    private ValuePublisher<Boolean> raffleShow;
    private final LineMatcher tickets = new LineMatcher(DailyPatterns.TICKETS);
    private ValuePublisher<String> kingToday;
    private ValuePublisher<Boolean> kingMetToday;
    private ValuePublisher<Long> kingLeftSeconds;
    private ValuePublisher<String> kingNextMissing;
    private ValuePublisher<Long> kingNextMissingSeconds;
    private ValuePublisher<Long> kingsMet;
    private ValuePublisher<Boolean> kingTalisman;
    private ValuePublisher<Boolean> kingShow;
    private ValuePublisher<Boolean> cultActive;
    private ValuePublisher<Long> cultSeconds;
    private ValuePublisher<Long> cultMeetings;
    private ValuePublisher<Boolean> cultShow;
    private ValuePublisher<Long> gourmandLeft;
    private ValuePublisher<Long> gourmandYours;
    private ValuePublisher<Long> gourmandCarried;
    private ValuePublisher<Boolean> gourmandShow;
    private Values values;
    private Settings settings;
    private InstantSource clock;
    private Tracker tracker;
    private Triggers triggers;
    private Alerts alerts;
    private PlayerPosition position;
    private DailyState state;
    private long day;
    private long carried;
    private record Gourmand(long left, long yours) {}
    private final TextMemo<Gourmand> readings = new TextMemo<>(raw -> {
        String line = raw.strip();
        var remaining = DailyPatterns.REMAINING.compiled().matcher(line);
        var personal = DailyPatterns.YOURS.compiled().matcher(line);
        long left = !remaining.matches() ? -1 : remaining.group("full") == null ? number(remaining.group("left")) : 0;
        return new Gourmand(left, personal.matches() ? number(personal.group("yours")) : -1);
    });
    /** Kept here too: Mining events may be switched off. */
    private final EventClock event = new EventClock();
    private boolean cultRunning;
    private int arrivalSeconds;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        position = context.service(PlayerPosition.class);
        game = context.service(SkyblockState.class);
        news = TOLD.open(context);
        raffleWarned = false;
        raffleTickets = context.own(values.publish(RAFFLE_TICKETS));
        raffleShow = context.own(values.publish(RAFFLE_SHOW));
        kingToday = context.own(values.publish(KING_TODAY));
        kingMetToday = context.own(values.publish(KING_MET_TODAY));
        kingLeftSeconds = context.own(values.publish(KING_LEFT));
        kingNextMissing = context.own(values.publish(KING_NEXT_MISSING));
        kingNextMissingSeconds = context.own(values.publish(KING_NEXT_MISSING_SECONDS));
        kingsMet = context.own(values.publish(KINGS_MET));
        kingTalisman = context.own(values.publish(KING_TALISMAN));
        kingShow = context.own(values.publish(KING_SHOW));
        cultActive = context.own(values.publish(CULT_ACTIVE));
        cultSeconds = context.own(values.publish(CULT_SECONDS));
        cultMeetings = context.own(values.publish(CULT_MEETINGS));
        cultShow = context.own(values.publish(CULT_SHOW));
        gourmandLeft = context.own(values.publish(GOURMAND_LEFT));
        gourmandYours = context.own(values.publish(GOURMAND_YOURS));
        gourmandCarried = context.own(values.publish(GOURMAND_CARRIED));
        gourmandShow = context.own(values.publish(GOURMAND_SHOW));

        Instant now = clock.instant();
        day = SkyblockCalendar.dayIndex(now);
        cultRunning = CultSchedule.current(now).active(now);
        reload();
        context.on(ProfileChanged.class, ignored -> reload());
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> reload()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> {
            if (!inMines()) carried = 0;
            arrivalSeconds = 0;
            refresh();
        }));
        context.own(values.observe(SkyblockValues.ARMOR_HELMET, ignored -> refresh()));
        for (var setting : List.of(HUD, KING_REMIND, CULT_REMIND_SECONDS, CULT_ANYWHERE, CULT_HUD_MINUTES, DON, RAFFLE, SOUND)) {
            context.own(settings.onChange(setting, ignored -> refresh()));
        }
        context.own(triggers.listen(Id.of("mining.kings_reset"), ignored ->
                save(new DailyState(Set.of(), false, state.lastKingDay(), state.lastCultStart()))));
        context.on(MenuChanged.class, event -> event.menu().ifPresent(menu -> visit(menu.title().strip())));
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), DailyPatterns.TALISMAN, ignored -> talisman()));
        context.own(chat.on(context.featureId(), DailyPatterns.ATTENDED, match -> attended(number(match.group("count")))));
        context.own(chat.on(context.featureId(), DailyPatterns.DON_FULL, ignored -> full()));

        context.own(values.observe(MiningEvents.EVENT, ignored -> eventChanged()));
        context.own(chat.on(context.featureId(), MiningEvents.STARTED, match -> {
            if (event.started(MiningTab.titleCase(match.group("event")), now())) eventChanged();
        }));
        context.own(chat.on(context.featureId(), MiningEvents.ENDED, match -> {
            if (event.ended(MiningTab.titleCase(match.group("event")), now())) eventChanged();
        }));
        context.on(TabWidgetChanged.class, changed -> {
            if (changed.widget().filter(EventClock::names).isPresent() && event.read(game.tabList(), now())) eventChanged();
        });
        event.read(game.tabList(), now());
        updateEvent();
        sidebar(game.sidebar());
        context.on(SidebarChanged.class, event -> sidebar(event.sidebar()));
        context.on(InventorySnapshot.class, inventory -> {
            if (!inMines()) return;
            carried = 0;
            for (int slot = 0; slot < 36; slot++) {
                var stack = inventory.slots().get(slot);
                if (stack != null && "MITHRIL_GOURMAND".equals(stack.id())) carried += stack.count();
            }
            if (gourmand()) gourmandCarried.set(carried);
        });
        context.scheduler().every(20, this::tick);
    }

    private boolean inMines() {
        return values.get(SkyblockValues.ISLAND).filter(MiningTab.DWARVEN_MINES::equals).isPresent();
    }

    private void reload() {
        state = DailyState.restore(tracker.label("state").orElse(""));
        // What is carried stays: the inventory can come before the profile id, and comes no second time.
        gourmandLeft.clear();
        gourmandYours.clear();
        raffleTickets.clear();
        long count = (long) tracker.total("cult_meetings");
        if (count > 0) cultMeetings.set(count);
        else cultMeetings.clear();
        arrivalSeconds = 0;
        refresh();
        // The profile can become known after the sidebar was read.
        if (raffle() || gourmand()) sidebar(game.sidebar());
    }

    private void save(DailyState next) {
        state = next;
        tracker.setLabel("state", next.save());
        refresh();
    }

    private void visit(String title) {
        if (!inMines() || !DailyPatterns.COMMISSIONS.compiled().matcher(title).matches()) return;
        if (values.get(SkyblockValues.HELD_ITEM).filter(item -> "ROYAL_PIGEON".equals(item.id())).isPresent()) return;
        var area = values.get(SkyblockValues.AREA).map(String::strip).filter(name -> !name.isEmpty());
        if (area.isPresent() && !DailyPatterns.PALACE.compiled().matcher(area.get()).matches()) return;
        var feet = position.feet();
        if (area.isEmpty() && feet.isEmpty()) return;
        var spot = new Vec3(KingRotation.KING_X, KingRotation.KING_Y, KingRotation.KING_Z);
        if (feet.isPresent() && feet.get().distanceTo(spot) > KingRotation.NEAR) return;
        String king = KingRotation.kingOn(SkyblockCalendar.dayIndex(clock.instant()));
        var met = new HashSet<>(state.met());
        if (!met.add(king)) return;
        save(new DailyState(met, false, state.lastKingDay(), state.lastCultStart()));
        triggers.fire(Id.of("mining.king_met"), Map.of("king", king, "met", (long) met.size()));
    }

    private void talisman() {
        if (!inMines() || state.talisman()) return;
        save(new DailyState(Set.copyOf(KingRotation.KINGS), true, state.lastKingDay(), state.lastCultStart()));
        triggers.fire(Id.of("mining.king_talisman"), Map.of());
    }

    private void refresh() {
        Instant now = clock.instant();
        long today = SkyblockCalendar.dayIndex(now);
        String king = KingRotation.kingOn(today);
        kingToday.set(king);
        kingMetToday.set(state.met().contains(king));
        kingLeftSeconds.set(seconds(now, SkyblockCalendar.startOfDay(today + 1)));
        kingsMet.set((long) state.met().size());
        kingTalisman.set(state.talisman());
        KingRotation.nextMissing(now, state.met()).ifPresentOrElse(slot -> {
            kingNextMissing.set(slot.king());
            kingNextMissingSeconds.set(seconds(now, slot.start()));
        }, () -> {
            kingNextMissing.clear();
            kingNextMissingSeconds.clear();
        });
        var meeting = CultSchedule.current(now);
        boolean active = meeting.active(now);
        long remaining = seconds(now, active ? meeting.end() : meeting.start());
        cultActive.set(active);
        cultSeconds.set(remaining);
        boolean hud = inMines() && settings.get(HUD);
        kingShow.set(hud && ready() && collecting());
        cultShow.set(hud && (active || remaining <= 60 * settings.get(CULT_HUD_MINUTES)
                || values.get(SkyblockValues.ARMOR_HELMET).filter(i -> "FALLEN_STAR_HAT".equals(i.id())).isPresent()));
        updateEvent();
    }

    private static long seconds(Instant now, Instant target) {
        return Math.max(0, target.getEpochSecond() - now.getEpochSecond());
    }

    /** The seven Kings matter once the player has begun to meet them, until they hold the talisman. */
    private boolean collecting() {
        return !state.met().isEmpty() && !state.talisman();
    }

    // Avoid flashing another profile's collection during a transfer. A position confirms
    // arrival, otherwise allow profile sync and fall back after a minute without either signal.
    private boolean ready() {
        return position.feet().isPresent() || arrivalSeconds >= 60
                || (arrivalSeconds >= 2 && values.get(SkyblockValues.PROFILE_ID).isPresent());
    }

    private void tick() {
        if (arrivalSeconds < 60) arrivalSeconds++;
        event.overdue(now());
        refresh();
        raffleEnding();
        Instant now = clock.instant();
        long today = SkyblockCalendar.dayIndex(now);
        String king = KingRotation.kingOn(today);
        boolean met = state.met().contains(king);
        if (day != today) {
            day = today;
            triggers.fire(Id.of("mining.king_new_day"), Map.of("king", king, "met", met));
        }
        if (ready() && inMines()
                && settings.get(KING_REMIND) && !met && collecting() && state.lastKingDay() != day) {
            save(new DailyState(state.met(), false, day, state.lastCultStart()));
            long left = seconds(now, SkyblockCalendar.startOfDay(day + 1));
            alerts.chat("Today's King: " + king + " · you have not met him · " + countdown(left)
                    + " left · " + state.met().size() + " of 7 Kings met");
        }

        var meeting = CultSchedule.current(now);
        boolean active = meeting.active(now);
        if (active && !cultRunning) triggers.fire(Id.of("mining.cult_started"), Map.of());
        cultRunning = active;
        long until = seconds(now, meeting.start());
        long remind = settings.get(CULT_REMIND_SECONDS);
        long lead = remind > 0 ? remind : 60; // the player's own rules hear of it also without the reminder
        if (!active && (arrivalSeconds >= 2 || ready() || until == lead)
                && until <= lead && (inMines() || settings.get(CULT_ANYWHERE))
                && state.lastCultStart() != meeting.start().getEpochSecond()) {
            stampCult(meeting.start());
            if (remind > 0) {
                alerts.asked("Star Cult meeting in " + countdown(until), 5);
                ping();
            }
            triggers.fire(Id.of("mining.cult_soon"), Map.of("seconds", until));
        }
    }

    static String countdown(long seconds) {
        return SkyblockCalendar.countdown(Duration.ofSeconds(seconds));
    }

    private void stampCult(Instant start) {
        save(new DailyState(state.met(), state.talisman(), state.lastKingDay(), start.getEpochSecond()));
    }

    private void attended(long count) {
        if (!inMines() || count < 1) return;
        tracker.replace("cult_meetings", count);
        cultMeetings.set(count);
        var now = clock.instant();
        var meeting = CultSchedule.current(now);
        if (meeting.active(now)) stampCult(meeting.start());
        triggers.fire(Id.of("mining.cult_attended"), Map.of("count", count));
    }

    private long now() { return clock.instant().getEpochSecond(); }

    private void eventChanged() {
        updateEvent();
        sidebar(game.sidebar());
    }

    private boolean gourmand() { return running("Mithril Gourmand"); }

    private boolean raffle() { return running("Raffle"); }

    private boolean running(String name) {
        return inMines() && values.get(MiningEvents.EVENT).or(event::event).filter(name::equals).isPresent();
    }

    /** Only for who takes part: somebody without a ticket is busy with something else. */
    private void raffleEnding() {
        long have = values.get(RAFFLE_TICKETS).orElse(0L);
        long left = values.get(MiningEvents.LEFT).orElseGet(() -> event.left(now()));
        if (raffleWarned || !settings.get(RAFFLE) || !raffle() || have <= 0 || have >= RAFFLE_MINIMUM
                || left <= 0 || left > RAFFLE_ENDING) return;
        raffleWarned = true;
        if (news.again(values.get(SkyblockValues.SERVER).orElse("") + " raffle")) return;
        long need = RAFFLE_MINIMUM - have;
        alerts.notice("minecraft:name_tag", "Raffle ends in " + left + "s · " + need
                + (need == 1 ? " more ticket or no reward" : " more tickets or no reward"), 3);
        ping();
        triggers.fire(Id.of("mining.raffle_ending"), Map.of("seconds", left, "tickets", have));
    }

    private void updateEvent() {
        if (raffle()) {
            raffleShow.set(settings.get(HUD));
        } else {
            raffleTickets.clear();
            raffleShow.clear();
            raffleWarned = false;
        }
        if (gourmand()) {
            gourmandCarried.set(carried);
            gourmandShow.set(settings.get(HUD));
        } else {
            gourmandLeft.clear();
            gourmandYours.clear();
            gourmandCarried.clear();
            gourmandShow.clear();
        }
    }

    private static long number(String text) {
        try {
            return Long.parseLong(text.replace(",", ""));
        } catch (NumberFormatException invalid) {
            return -1;
        }
    }

    private void sidebar(Sidebar sidebar) {
        if (raffle()) {
            for (String raw : sidebar.lines()) {
                var match = tickets.match(raw.strip());
                if (match != null && number(match.group("tickets")) >= 0) raffleTickets.set(number(match.group("tickets")));
            }
            return;
        }
        if (!gourmand()) return;
        readings.begin(DailyPatterns.REMAINING.compiled(), DailyPatterns.YOURS.compiled());
        for (String raw : sidebar.lines()) {
            var reading = readings.get(raw);
            if (reading.left() >= 0) gourmandLeft.set(reading.left());
            if (reading.yours() >= 0) gourmandYours.set(reading.yours());
        }
    }

    private void full() {
        if (!inMines()) return;
        triggers.fire(Id.of("mining.don_full"), Map.of("carried", carried));
        if (settings.get(DON) && carried > 0) {
            alerts.chat("Don Expresso is full · you carry " + carried + " Tasty Mithril · /tptodonexpresso");
            ping();
        }
    }

    private void ping() {
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
    }
}
