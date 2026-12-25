package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.Duration;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Sowdust per hour while farming, from the sidebar, and the time to an amount the player saves for. */
@RegisterFeature(id = "garden.sowdust", islands = {"garden"}, ownOnly = true)
public final class Sowdust implements Feature {
    /** The most a profile can hold is 250,000,000 (SkyHanni SowdustAchievement.kt). */
    public static final Setting<Long> GOAL = Setting.wholeNumber("garden.sowdust.goal", 0, 0, 250_000_000);
    public static final Setting<Boolean> GOAL_ALERT = Setting.toggle("garden.sowdust.goal_alert", true);
    public static final ValueKey<Long> AMOUNT = ValueKey.of("garden.sowdust", Long.class);
    public static final ValueKey<Long> PER_HOUR = ValueKey.of("garden.sowdust_per_hour", Long.class);
    public static final ValueKey<Long> SESSION = ValueKey.of("garden.sowdust_session", Long.class);
    public static final ValueKey<Long> GOAL_LEFT = ValueKey.of("garden.sowdust_goal_left", Long.class);
    public static final ValueKey<Long> GOAL_ETA = ValueKey.of("garden.sowdust_goal_eta", Long.class);
    private static final Id REACHED = Id.of("garden.sowdust_goal");

    private static final class Session {
        final SowdustMeter meter = new SowdustMeter();
        /** The goal the balance was seen below, so reaching it is news; 0 for none. */
        long below;
    }

    private static final Kept<Session> KEPT = new Kept<>(Session::new);

    private Values values;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource clock;
    private ValuePublisher<Long> amount;
    private ValuePublisher<Long> perHour;
    private ValuePublisher<Long> gained;
    private ValuePublisher<Long> left;
    private ValuePublisher<Long> eta;
    private Session session;

    @Override
    public void activate(FeatureContext ctx) {
        GardenReadings.FARMING.join(ctx);
        values = ctx.service(Values.class);
        settings = ctx.service(Settings.class);
        alerts = ctx.service(Alerts.class);
        triggers = ctx.service(Triggers.class);
        clock = ctx.service(InstantSource.class);
        amount = ctx.own(values.publish(AMOUNT));
        perHour = ctx.own(values.publish(PER_HOUR));
        gained = ctx.own(values.publish(SESSION));
        left = ctx.own(values.publish(GOAL_LEFT));
        eta = ctx.own(values.publish(GOAL_ETA));
        session = KEPT.open(ctx);
        session.meter.restart();
        SkyblockState state = ctx.service(SkyblockState.class);
        ctx.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            session = KEPT.of(values);
            read(state.sidebar());
            publish();
        }));
        read(state.sidebar());
        ctx.on(SidebarChanged.class, event -> read(event.sidebar()));
        ctx.own(settings.onChange(GOAL, ignored -> {
            session.meter.last().ifPresent(this::goal);
            publish();
        }));
        ctx.scheduler().every(20, this::publish);
        publish();
    }

    private void read(Sidebar sidebar) {
        // The sidebar comes seconds before the profile's id. Until then this can be another profile's balance.
        if (values.get(SkyblockValues.PROFILE_ID).isEmpty()) return;
        for (String line : sidebar.lines()) {
            Optional<SowdustMeter.Reading> found = SowdustMeter.Reading.read(line);
            if (found.isEmpty()) continue;
            var reading = found.get();
            if (reading.equals(session.meter.last().orElse(null))) return;
            count();
            session.meter.read(reading);
            goal(reading);
            publish();
            return;
        }
    }

    private void count() {
        session.meter.farming(values.get(FarmingRate.CROP).isPresent(), clock.millis());
    }

    private void goal(SowdustMeter.Reading reading) {
        long goal = settings.get(GOAL);
        if (goal == 0) return;
        if (reading.amount() + reading.unit() < goal) {
            session.below = goal;
        } else if (session.below == goal && reading.least() >= goal) {
            session.below = 0;
            triggers.fire(REACHED, Map.of("goal", goal, "balance", reading.amount()));
            if (!settings.get(GOAL_ALERT)) return;
            alerts.notice("minecraft:wheat_seeds", "Sowdust goal reached · " + GardenHud.compact(goal), 3);
            alerts.sound(Alerts.Sound.PING);
        }
    }

    private void publish() {
        count();
        var meter = session.meter;
        meter.last().filter(SowdustMeter.Reading::exact).map(SowdustMeter.Reading::amount)
                .ifPresentOrElse(amount::set, amount::clear);
        long hourly = meter.perHour().orElse(0);
        long missing = meter.balance() < 0 ? 0 : settings.get(GOAL) - meter.balance();
        put(perHour, hourly);
        put(gained, meter.gained());
        put(left, missing);
        put(eta, missing > 0 && hourly > 0 ? (long) Math.ceil(missing * 3600.0 / hourly) : 0);
    }

    private static void put(ValuePublisher<Long> out, long n) {
        if (n > 0) out.set(n);
        else out.clear();
    }

    /** Rows for the Garden card's details. */
    static void rows(ValueReader values, List<Element> lines) {
        var hourly = values.get(PER_HOUR);
        var missing = values.get(GOAL_LEFT);
        if (hourly.isEmpty() && missing.isEmpty()) return;
        values.get(SkyblockValues.SOWDUST).ifPresent(n -> lines.add(Ui.row("Sowdust", GardenHud.compact(n)
                + hourly.map(h -> " · " + GardenHud.compact(h) + "/h").orElse(""))));
        missing.ifPresent(n -> lines.add(Ui.row("Sowdust goal", GardenHud.compact(n) + " left"
                + values.get(GOAL_ETA).map(s -> " · " + SkyblockCalendar.countdown(Duration.ofSeconds(s))).orElse(""))));
    }
}
