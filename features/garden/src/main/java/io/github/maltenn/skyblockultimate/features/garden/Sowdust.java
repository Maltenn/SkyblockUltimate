package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.Map;
import java.util.Optional;

/** Sowdust per hour while farming, from the sidebar, and the time to an amount the player saves for. */
@RegisterFeature(id = "garden.sowdust", islands = {"garden"}, ownOnly = true)
public final class Sowdust implements Feature {
    /** The most a profile can hold is 250,000,000 (SkyHanni SowdustAchievement.kt). */
    public static final Setting<Long> GOAL = Setting.wholeNumber("garden.sowdust.goal", 0, 0, 250_000_000);
    public static final ValueKey<Long> AMOUNT = ValueKey.of("garden.sowdust", Long.class);
    public static final ValueKey<Long> PER_HOUR = ValueKey.of("garden.sowdust_per_hour", Long.class);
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
        eta = ctx.own(values.publish(GOAL_ETA));
        session = KEPT.open(ctx);
        session.meter.restart();
        ctx.own(values.observe(SkyblockValues.PROFILE_ID, id -> session = KEPT.of(values)));
        read(ctx.service(SkyblockState.class).sidebar());
        ctx.on(SidebarChanged.class, event -> read(event.sidebar()));
        ctx.scheduler().every(20, this::publish);
    }

    private void read(Sidebar sidebar) {
        for (String line : sidebar.lines()) {
            Optional<SowdustMeter.Reading> found = SowdustMeter.Reading.read(line);
            if (found.isEmpty()) continue;
            var reading = found.get();
            if (reading.equals(session.meter.last().orElse(null))) return;
            count();
            session.meter.read(reading);
            goal(reading);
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
            triggers.fire(REACHED, Map.of("goal", goal));
            alerts.notice("minecraft:wheat_seeds", "Sowdust goal reached · " + GardenHud.compact(goal), 3);
            alerts.sound(Alerts.Sound.PING);
        }
    }

    private void publish() {
        count();
        var last = session.meter.last();
        last.filter(SowdustMeter.Reading::exact).map(SowdustMeter.Reading::amount)
                .ifPresentOrElse(amount::set, amount::clear);
        var rate = session.meter.perHour();
        rate.ifPresentOrElse(perHour::set, perHour::clear);
        long left = settings.get(GOAL) - last.map(SowdustMeter.Reading::amount).orElse(Long.MAX_VALUE);
        if (rate.isPresent() && left > 0) eta.set((long) Math.ceil(left * 3600.0 / rate.getAsLong()));
        else eta.clear();
    }
}
