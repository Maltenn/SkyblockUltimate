package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayDeque;
import java.util.DoubleSummaryStatistics;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Quest-local pace and warning, with a separate running mean for each boss and tier. */
final class SlayerSpawn {
    private record Sample(long time, long xp) {
    }

    private final Map<String, DoubleSummaryStatistics> steps = new HashMap<>();
    private final ArrayDeque<Sample> samples = new ArrayDeque<>();
    private final InstantSource clock;
    private final Alerts alerts;
    private final Triggers triggers;
    private final Settings settings;
    private final ValuePublisher<Long> current;
    private final ValuePublisher<Long> needed;
    private final ValuePublisher<Long> left;
    private final ValuePublisher<Double> percent;
    private final ValuePublisher<Double> perKill;
    private final ValuePublisher<Long> kills;
    private final ValuePublisher<Long> eta;
    private String boss;
    private Optional<String> profile;
    private boolean warned;
    private boolean visible;
    private long remaining;

    SlayerSpawn(FeatureContext context) {
        clock = context.service(InstantSource.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        settings = context.service(Settings.class);
        Values values = context.service(Values.class);
        current = context.own(values.publish(SlayerTracker.XP_CURRENT));
        needed = context.own(values.publish(SlayerTracker.XP_NEEDED));
        left = context.own(values.publish(SlayerTracker.XP_LEFT));
        percent = context.own(values.publish(SlayerTracker.SPAWN_PERCENT));
        perKill = context.own(values.publish(SlayerTracker.XP_PER_KILL));
        kills = context.own(values.publish(SlayerTracker.KILLS_LEFT));
        eta = context.own(values.publish(SlayerTracker.SPAWN_ETA_SECONDS));
        context.on(ProfileChanged.class, event -> event.previous().ifPresent(previous -> resetProfile()));
        // A UUID can arrive after the first quest sidebar. Only a switch invalidates those samples.
        profile = values.get(SkyblockValues.PROFILE_ID);
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            if (profile.isPresent() && !profile.equals(id)) {
                resetProfile();
            }
            profile = id;
        }));
        context.scheduler().every(20, () -> {
            if (visible && samples.size() > 1) {
                updateEta(clock.millis());
            }
        });
    }

    private void resetProfile() {
        steps.clear();
        reset();
    }

    void reset() {
        boss = null;
        samples.clear();
        warned = false;
        hide();
    }

    private void hide() {
        visible = false;
        current.clear();
        needed.clear();
        left.clear();
        percent.clear();
        perKill.clear();
        kills.clear();
        eta.clear();
    }

    void sidebar(Optional<SlayerTracker.Quest> quest) {
        if (quest.isPresent() && !quest.get().boss().equals(boss)) {
            reset();
            boss = quest.get().boss();
        }
        // A partial or missing sidebar hides the estimates without starting a new quest.
        if (quest.isEmpty() || quest.get().amount().isEmpty()) {
            hide();
            return;
        }
        SlayerTracker.Progress progress = quest.get().amount().get();
        long xp = progress.current();
        long now = clock.millis();
        DoubleSummaryStatistics mean = steps.computeIfAbsent(boss, key -> new DoubleSummaryStatistics());
        if (!samples.isEmpty()) {
            long delta = xp - samples.getLast().xp();
            if (delta < 0) {
                samples.clear();
                warned = false;
            } else if (delta > 0 && !progress.kills()) {
                mean.accept(delta);
            }
        }
        if (samples.isEmpty() || samples.getLast().xp() != xp) {
            samples.addLast(new Sample(now, xp));
        }
        visible = true;
        remaining = progress.total() - xp;
        double completion = 100.0 * xp / progress.total();
        current.set(xp);
        needed.set(progress.total());
        left.set(remaining);
        percent.set(completion);
        double step = progress.kills() ? 1 : mean.getAverage();
        long count = -1;
        if (step > 0) {
            count = (long) Math.ceil(remaining / step);
            perKill.set(step);
            kills.set(count);
        } else {
            perKill.clear();
            kills.clear();
        }
        long seconds = updateEta(now);
        if (warned || remaining == 0 || !settings.get(SlayerTracker.SPAWN_SOON)) {
            return;
        }
        boolean nearKills = count > 0 && count <= settings.get(SlayerTracker.SPAWN_SOON_KILLS);
        boolean nearTime = seconds > 0 && seconds <= settings.get(SlayerTracker.SPAWN_SOON_SECONDS);
        if (nearKills || nearTime || completion >= settings.get(SlayerTracker.SPAWN_SOON_PERCENT)) {
            warned = true;
            triggers.fire(Id.of("slayer.spawn_soon"), Map.of("boss", boss, "percent", completion,
                    "xp_left", remaining, "kills_left", count, "eta_seconds", seconds));
            String title = nearTime && !nearKills ? "Boss in ~" + seconds + "s"
                    : count > 0 ? "Boss in " + killsLabel(count) : "Boss soon (" + (int) completion + "%)";
            alerts.title(title, 3);
            alerts.sound(Alerts.Sound.WARNING);
        }
    }

    // Keep the value at the window boundary as the baseline, including idle time in the rate.
    private long updateEta(long now) {
        long cutoff = now - 60_000;
        while (samples.size() > 1 && samples.getFirst().time() < cutoff) {
            Sample first = samples.removeFirst();
            if (samples.getFirst().time() > cutoff) {
                samples.addFirst(first);
                break;
            }
        }
        long elapsed = now - Math.max(cutoff, samples.getFirst().time());
        long gained = samples.getLast().xp() - samples.getFirst().xp();
        if (elapsed <= 0 || gained <= 0) {
            eta.clear();
            return -1;
        }
        long seconds = (long) Math.ceil(remaining * (double) elapsed / (1000.0 * gained));
        eta.set(seconds);
        return seconds;
    }

    static String killsLabel(long count) {
        return "~" + count + (count == 1 ? " kill" : " kills");
    }
}
