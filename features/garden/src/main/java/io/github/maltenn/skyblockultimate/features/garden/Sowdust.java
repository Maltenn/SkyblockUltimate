package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Sowdust per hour of farming and the time to a balance the player saves for (Garden Chip upgrades). The sidebar
 * may shorten the number while farming, so the pace compares exact readings with the time farmed between them.
 */
@RegisterFeature(id = "garden.sowdust", islands = {"garden"})
public final class Sowdust implements Feature {
    /** A balance to save for, such as {@code 2.5m}. Empty: none. */
    public static final Setting<String> GOAL = Setting.text("garden.sowdust.goal", "");
    public static final Setting<Boolean> GOAL_ALERT = Setting.toggle("garden.sowdust.goal_alert", true);

    public static final ValueKey<Long> PER_HOUR = ValueKey.of("garden.sowdust_per_hour", Long.class);
    public static final ValueKey<Long> SESSION = ValueKey.of("garden.sowdust_session", Long.class);
    public static final ValueKey<Long> GOAL_LEFT = ValueKey.of("garden.sowdust_goal_left", Long.class);
    public static final ValueKey<Long> GOAL_SECONDS = ValueKey.of("garden.sowdust_goal_seconds", Long.class);

    private static final Kept<SowdustPace> PACE = new Kept<>(SowdustPace::new);

    private Values values;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private SowdustPace pace;
    private ValuePublisher<Long> perHour, session, left, seconds;

    @Override
    public void activate(FeatureContext ctx) {
        values = ctx.service(Values.class);
        settings = ctx.service(Settings.class);
        alerts = ctx.service(Alerts.class);
        triggers = ctx.service(Triggers.class);
        perHour = ctx.own(values.publish(PER_HOUR));
        session = ctx.own(values.publish(SESSION));
        left = ctx.own(values.publish(GOAL_LEFT));
        seconds = ctx.own(values.publish(GOAL_SECONDS));
        pace = PACE.open(ctx);
        values.get(SkyblockValues.SOWDUST).ifPresent(this::read);
        ctx.own(values.observe(SkyblockValues.SOWDUST, next -> next.ifPresent(this::read)));
        ctx.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> {
            pace = PACE.of(values);
            publish();
            // A new profile starts from the balance on screen.
            values.get(SkyblockValues.SOWDUST).ifPresent(this::read);
        }));
        ctx.own(settings.onChange(GOAL, ignored -> publish()));
        ctx.scheduler().every(20, () -> pace.second(values.get(FarmingRate.CROP).isPresent()));
        publish();
    }

    private void read(long balance) {
        // The sidebar comes seconds before the profile's id. Until then this can be another profile's balance.
        if (values.get(SkyblockValues.PROFILE_ID).isEmpty()) return;
        long before = pace.balance();
        pace.read(balance);
        publish();
        long goal = goal();
        if (goal <= 0 || before < 0 || before >= goal || balance < goal) return;
        triggers.fire(Id.of("garden.sowdust_goal"), Map.of("goal", goal, "balance", balance));
        if (settings.get(GOAL_ALERT)) {
            alerts.line("Sowdust goal reached · " + GardenHud.compact(goal), 3);
            alerts.sound(Alerts.Sound.PING);
        }
    }

    private long goal() {
        return GardenTab.number(settings.get(GOAL)).orElse(0);
    }

    private void publish() {
        long hourly = pace.perHour();
        put(perHour, hourly);
        put(session, pace.gained());
        long goal = goal();
        long missing = goal > 0 && pace.balance() >= 0 ? goal - pace.balance() : 0;
        put(left, missing);
        put(seconds, missing > 0 && hourly > 0 ? (long) Math.ceil(missing * 3600.0 / hourly) : 0);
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
                + values.get(GOAL_SECONDS).map(s -> " · " + SkyblockCalendar.countdown(Duration.ofSeconds(s))).orElse(""))));
    }
}
