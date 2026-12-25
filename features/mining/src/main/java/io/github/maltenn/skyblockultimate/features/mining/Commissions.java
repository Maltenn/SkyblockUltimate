package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;

/**
 * Commissions (roadmap area 7, feature 1) from the tab list's {@code Commissions} widget: each
 * commission with its progress and an estimate of the time left from your own pace, how many you
 * finished this session and per hour, and an alert the moment one is done. Counts are kept per
 * profile in the {@code commissions} tracker.
 *
 * <p>Publishes {@code mining.commissions} (one line per commission: {@code Goblin Slayer: 40% ~3m},
 * {@code Mithril Miner: DONE}), {@code mining.commissions_done} (finished and not yet claimed),
 * {@code mining.commissions_session} and {@code mining.commissions_per_hour}; fires
 * {@code mining.commission_done} (field {@code name}). See MiningPatterns for tab syntax.
 */
@RegisterFeature(id = "mining.commissions", islands = {MiningTab.DWARVEN_MINES, MiningTab.CRYSTAL_HOLLOWS,
        MiningTab.MINESHAFT})
public final class Commissions implements Feature {
    public static final ValueKey<String> LIST = ValueKey.of("mining.commissions", String.class);
    public static final ValueKey<Long> DONE = ValueKey.of("mining.commissions_done", Long.class);
    public static final ValueKey<Long> SESSION = ValueKey.of("mining.commissions_session", Long.class);
    public static final ValueKey<Long> PER_HOUR = ValueKey.of("mining.commissions_per_hour", Long.class);
    public static final Setting<Boolean> DONE_ALERT = Setting.toggle("mining.commissions.done_alert", true);
    public static final Id TRACKER = Id.of("commissions");

    /** Below this much watched progress the time left is not shown, it would jump around. */
    static final Duration MIN_SPAN = Duration.ofSeconds(20);

    /** What is known of one commission: its first reading (for the pace) and its latest. */
    record Progress(double firstPercent, Instant firstSeen, double percent, Instant seen) {
        boolean done() {
            return percent >= 100;
        }

        /** Seconds left at the pace since it was first seen; empty without enough progress. */
        Optional<Long> secondsLeft() {
            double gained = percent - firstPercent;
            Duration span = Duration.between(firstSeen, seen);
            if (done() || gained <= 0 || span.compareTo(MIN_SPAN) < 0) {
                return Optional.empty();
            }
            return Optional.of(Math.round((100 - percent) * span.toMillis() / gained / 1000));
        }
    }

    private final Map<String, Progress> progress = new LinkedHashMap<>();

    @Override
    public void activate(FeatureContext context) {
        Values values = context.service(Values.class);
        Settings settings = context.service(Settings.class);
        Alerts alerts = context.service(Alerts.class);
        Triggers triggers = context.service(Triggers.class);
        InstantSource clock = context.service(InstantSource.class);
        Tracker tracker = context.service(Trackers.class).tracker(TRACKER);
        ValuePublisher<String> list = context.own(values.publish(LIST));
        ValuePublisher<Long> done = context.own(values.publish(DONE));
        ValuePublisher<Long> session = context.own(values.publish(SESSION));
        ValuePublisher<Long> perHour = context.own(values.publish(PER_HOUR));
        progress.clear();

        Runnable publishRate = () -> {
            session.set(Math.round(tracker.session("done")));
            perHour.set(Math.round(tracker.perHour("done")));
        };
        context.own(tracker.onReset(publishRate));
        MiningTab.watch(context, "Commissions", widget -> {
            if (widget.isEmpty()) {
                return;
            }
            for (String name : read(widget.get(), clock.instant())) {
                tracker.add("done", 1);
                triggers.fire(Id.of("mining.commission_done"), Map.of("name", name));
                if (settings.get(DONE_ALERT)) {
                    boolean callable = values.get(CallKey.HAND_IN).orElse(false);
                    alerts.notice("minecraft:writable_book", name + " done"
                            + (callable ? " · /call " + CallKey.MISMYLA : ""), callable ? 4 : 2);
                    alerts.sound(Alerts.Sound.BELL);
                }
            }
            list.set(text());
            done.set(progress.values().stream().filter(Progress::done).count());
            publishRate.run();
        });
        context.scheduler().every(200, publishRate);
        publishRate.run();
    }

    /** Reads the widget; returns the commissions that just turned done. */
    List<String> read(TabWidget widget, Instant now) {
        Map<String, Progress> next = new LinkedHashMap<>();
        List<String> finished = new ArrayList<>();
        var commission = new LineMatcher(MiningPatterns.COMMISSION);
        for (String line : widget.lines()) {
            Matcher m = commission.match(line.strip());
            if (m == null) {
                continue;
            }
            String name = m.group("name").strip();
            String state = m.group("state");
            double percent = state.equals("DONE") ? 100 : Double.parseDouble(state.substring(0, state.length() - 1));
            Progress old = progress.get(name);
            if (old == null || percent < old.percent()) {
                next.put(name, new Progress(percent, now, percent, now));
            } else {
                next.put(name, new Progress(old.firstPercent(), old.firstSeen(), percent, now));
                if (percent >= 100 && !old.done()) {
                    finished.add(name);
                }
            }
        }
        progress.clear();
        progress.putAll(next);
        return finished;
    }

    /** One line per commission, as published. */
    String text() {
        StringBuilder out = new StringBuilder();
        progress.forEach((name, p) -> {
            if (!out.isEmpty()) {
                out.append('\n');
            }
            out.append(name).append(": ");
            if (p.done()) {
                out.append("DONE");
            } else {
                out.append(Math.round(Math.floor(p.percent()))).append('%');
                p.secondsLeft().ifPresent(s -> out.append(" ~").append(MiningTab.duration(s)));
            }
        });
        return out.toString();
    }
}
