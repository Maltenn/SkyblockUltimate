package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The next bank interest and what it paid so far. Interest is paid when a season (three SkyBlock months) begins: in
 * recording 2026-12-14-menus the tab list went from "15 Hours" to "14 Hours" as Winter 18th began, exactly 15 hours
 * before Early Spring 1st. So the countdown needs neither the menu nor the tab list.
 */
@RegisterFeature(id = "everyday.bank_interest")
public final class BankInterest implements Feature {
    public static final String ID = "everyday.bank_interest";
    public static final Setting<Boolean> REMIND = Setting.toggle(ID + ".remind", false);
    public static final Setting<Long> REMIND_MINUTES = Setting.wholeNumber(ID + ".remind_minutes", 10, 1, 120);
    public static final Setting<Long> MIN_PURSE =
            Setting.wholeNumber(ID + ".min_purse", 1_000_000, 0, 1_000_000_000);

    public static final ValueKey<Long> SECONDS = ValueKey.of("bank.interest_seconds", Long.class);
    public static final ValueKey<Long> EXPECTED = ValueKey.of("bank.interest_expected", Long.class);
    public static final ValueKey<Long> LAST = ValueKey.of("bank.interest_last", Long.class);
    public static final ValueKey<Long> TOTAL = ValueKey.of("bank.interest_total", Long.class);

    static final long SEASON_SECONDS = 3L * SkyblockCalendar.DAYS_PER_MONTH * SkyblockCalendar.DAY_SECONDS;

    private record Payout(long coins, String account, boolean away, long at) {}

    /** What came while joining, before the profile was known: the counters still belong to the one before. */
    private final List<Payout> early = new ArrayList<>();
    private InstantSource clock;
    private Values values;
    private Settings settings;
    private Tracker tracker;
    private ValuePublisher<Long> seconds, expected, last, total;

    @Override
    public void activate(FeatureContext context) {
        clock = context.service(InstantSource.class);
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        tracker = context.service(Trackers.class).tracker(Id.of("bank"));
        Alerts alerts = context.service(Alerts.class);
        Triggers triggers = context.service(Triggers.class);
        seconds = context.own(values.publish(SECONDS));
        expected = context.own(values.publish(EXPECTED));
        last = context.own(values.publish(LAST));
        total = context.own(values.publish(TOTAL));

        context.own(context.service(ChatPatterns.class).on(context.featureId(), BankPatterns.INTEREST, match -> {
            var payout = new Payout(Math.round(BankPatterns.coins(match.group("coins")).orElse(0)),
                    match.group("account"), match.group("away") != null, clock.instant().getEpochSecond());
            if (values.get(SkyblockValues.PROFILE_ID).isPresent()) paid(payout, triggers);
            else early.add(payout);
        }));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresent(ignored -> {
            early.forEach(payout -> paid(payout, triggers));
            early.clear();
            publish();
        })));
        project(context.service(SkyblockState.class).tabList().widget("Profile"));
        context.on(TabWidgetChanged.class, change -> {
            if (change.name().equals("Profile")) project(change.widget());
        });
        context.scheduler().every(20, () -> {
            long left = left(clock.instant());
            seconds.set(left);
            remind(left, alerts);
        });
        seconds.set(left(clock.instant()));
        publish();

        context.own(context.service(Hud.class).add(HudWidget.builder(ID).name("Bank interest")
                .placement(Placement.below(CoinTracker.WIDGET, 4))
                .content(BankInterest::content)
                .hiddenByDefault()
                .preview(SECONDS, 53_940L).preview(EXPECTED, 959_100L).preview(TOTAL, 12_400_000L)
                .build()));
    }

    /** Seconds until the next season begins. */
    static long left(Instant now) {
        return SEASON_SECONDS - Math.floorMod(now.getEpochSecond() - SkyblockCalendar.EPOCH_SECOND, SEASON_SECONDS);
    }

    private void project(Optional<TabWidget> profile) {
        if (profile.isEmpty()) return; // keep the last reading while the tab list is rebuilt
        profile.get().value("Interest").map(BankPatterns.PROJECTED.compiled()::matcher)
                .filter(match -> match.matches()).map(match -> BankPatterns.coins(match.group("coins")))
                .ifPresentOrElse(coins -> expected.set(Math.round(coins.orElse(0))), expected::clear);
    }

    /** A solo and a co-op account each send a line, seconds apart. The last payout is the sum of both. */
    private void paid(Payout payout, Triggers triggers) {
        long coins = payout.coins();
        if (coins <= 0) return;
        boolean same = payout.at() - number("paid_at") < 60;
        tracker.setLabel("last", Long.toString(same ? number("last") + coins : coins));
        tracker.setLabel("paid_at", Long.toString(payout.at()));
        tracker.add("interest", coins);
        publish();
        triggers.fire(Id.of("bank.interest"), Map.of("coins", coins, "account", payout.account(),
                "away", payout.away()));
    }

    private void remind(long left, Alerts alerts) {
        if (!settings.get(REMIND) || left > settings.get(REMIND_MINUTES) * 60) return;
        // The note about this payout is in the profile's own counters.
        if (values.get(SkyblockValues.PROFILE_ID).isEmpty()) return;
        long purse = values.get(SkyblockValues.PURSE).orElse(0L);
        if (purse <= 0 || purse < settings.get(MIN_PURSE)) return;
        // Once per payout, also after a warp.
        long payout = Math.floorDiv(clock.instant().getEpochSecond() - SkyblockCalendar.EPOCH_SECOND, SEASON_SECONDS);
        if (number("reminded") == payout) return;
        tracker.setLabel("reminded", Long.toString(payout));
        alerts.notice("minecraft:gold_ingot", "Bank interest in " + SkyblockCalendar.countdown(Duration.ofSeconds(left))
                + " · " + Format.shortNumber(purse) + " in purse", 4);
    }

    private long number(String label) {
        try {
            return tracker.label(label).map(Long::parseLong).orElse(0L);
        } catch (NumberFormatException e) {
            return 0; // damaged save
        }
    }

    private void publish() {
        long sum = Math.round(tracker.total("interest"));
        if (sum > 0) total.set(sum);
        else total.clear();
        long paid = number("last");
        if (paid > 0) last.set(paid);
        else last.clear();
    }

    static Element content(ValueReader reader) {
        Optional<Long> left = reader.get(SECONDS);
        if (left.isEmpty()) return Element.EMPTY;
        List<Element> rows = new ArrayList<>();
        rows.add(Ui.row("Next", SkyblockCalendar.countdown(Duration.ofSeconds(left.get()))));
        reader.get(EXPECTED).ifPresent(coins -> rows.add(Ui.row("Expected", Format.shortNumber(coins))));
        reader.get(TOTAL).ifPresent(coins -> rows.add(Ui.row("Earned", Format.shortNumber(coins))));
        return Ui.card(Ui.header("Bank interest"), rows);
    }
}
