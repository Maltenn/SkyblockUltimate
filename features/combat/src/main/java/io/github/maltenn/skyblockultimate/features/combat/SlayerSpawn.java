package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ProfileChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.KillCredited;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import java.time.InstantSource;
import java.util.ArrayDeque;
import java.util.DoubleSummaryStatistics;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Quest-local pace and warning, with a separate running mean for each boss and tier. */
final class SlayerSpawn {
    private record Sample(long time, long xp, SlayerKillXp.Step step) {
    }

    /** The quest that was warned about; it outlives an island change. */
    static final class Warning {
        private String boss;
        private long xp;
    }

    private Warning warning = new Warning();
    /** No reading since arriving: a quest already past the limit is a state, not news. */
    private boolean first = true;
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
    private final SlayerKillXp mobs;
    private Subscription demand = () -> {};
    private final ValuePublisher<String> target;
    private final ValuePublisher<Double> targetXp;
    private final ValuePublisher<Long> targetLeft;
    private final ValuePublisher<String> byMob;
    private SlayerTracker.Progress bar;

    private long targetCount;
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
        target = context.own(values.publish(SlayerTracker.KILL_TARGET));
        targetXp = context.own(values.publish(SlayerTracker.KILL_TARGET_XP));
        targetLeft = context.own(values.publish(SlayerTracker.KILL_TARGET_LEFT));
        byMob = context.own(values.publish(SlayerTracker.KILLS_LEFT_BY_MOB));
        mobs = new SlayerKillXp(context.service(Trackers.class).tracker(Id.of("slayer_mobs")), triggers);
        Mobs source = context.service(Mobs.class);
        if (settings.get(SlayerTracker.KILLS_BY_MOB)) {
            demand = source.need();
        }
        context.own((Subscription) () -> demand.close());
        context.on(MobDied.class, death -> {
            if (!settings.get(SlayerTracker.KILLS_BY_MOB) || (bar != null && bar.kills())) {
                return;
            }
            long now = clock.millis();
            mobs.death(now, bar == null ? null : boss, death);
            if (visible) {
                estimate(now);
            }
        });
        // A left click is already on the death itself; this is the later proof for bows and abilities.
        context.on(KillCredited.class, kill -> {
            if (kill.proof() != KillCredited.Proof.COMBAT_XP || !settings.get(SlayerTracker.KILLS_BY_MOB)
                    || (bar != null && bar.kills())) {
                return;
            }
            long now = clock.millis();
            mobs.credited(now, bar == null ? null : boss, kill.death());
            if (visible) {
                estimate(now);
            }
        });
        context.own(settings.onChange(SlayerTracker.KILLS_BY_MOB, enabled -> {
            demand.close();
            if (enabled) {
                demand = source.need();
            }
            mobs.reset(true);
            if (visible) {
                estimate(clock.millis());
            }
        }));
        context.on(ProfileChanged.class, event -> event.previous().ifPresent(previous -> resetProfile()));
        // A UUID can arrive after the first quest sidebar. Only a switch invalidates those samples.
        profile = values.get(SkyblockValues.PROFILE_ID);
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            if (id.isEmpty()) {
                return;
            }
            if (profile.isPresent() && !profile.equals(id)) {
                resetProfile();
            }
            profile = id;
        }));
        context.scheduler().every(20, () -> {
            if (visible) {
                long now = clock.millis();
                updateKills(now);
                updateEta(now);
            }
        });
    }

    private void resetProfile() {
        steps.clear();
        mobs.reset(true);
        clear();
        first = true;
    }

    void warning(Warning kept) {
        warning = kept;
    }

    /** The quest started or ended. */
    void reset() {
        first = false;
        warning.boss = null;
        clear();
    }

    private void clear() {
        boss = null;
        bar = null;
        mobs.reset(false);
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
        clearTarget();
        byMob.clear();
    }

    private void clearTarget() {
        target.clear();
        targetXp.clear();
        targetLeft.clear();
        targetCount = -1;
    }

    void sidebar(Optional<SlayerTracker.Quest> quest) {
        if (quest.isPresent() && !quest.get().boss().equals(boss)) {
            clear();
            boss = quest.get().boss();
        }
        // A partial or missing sidebar hides the estimates without starting a new quest.
        if (quest.isEmpty() || quest.get().amount().isEmpty()) {
            if (quest.isPresent() && SlayerTracker.fighting(quest.get().progress())) {
                reset();
            } else {
                hide();
            }
            return;
        }
        SlayerTracker.Progress progress = quest.get().amount().get();
        long xp = progress.current();
        long now = clock.millis();
        if (bar != null && (bar.kills() != progress.kills() || bar.total() != progress.total()
                || xp < bar.current())) {
            samples.clear();
            mobs.reset(true);
            warned = false;
        }
        bar = progress;
        boolean arrival = first;
        first = false;
        if (arrival && boss.equals(warning.boss) && xp >= warning.xp) {
            warned = true;
        }
        SlayerKillXp.Step paired = null;
        DoubleSummaryStatistics mean = steps.computeIfAbsent(boss, key -> new DoubleSummaryStatistics());
        if (!samples.isEmpty()) {
            long delta = xp - samples.getLast().xp();
            if (delta > 0 && !progress.kills()) {
                mean.accept(delta);
                if (settings.get(SlayerTracker.KILLS_BY_MOB)) {
                    paired = mobs.step(now, boss, delta);
                }
            }
        }
        if (samples.isEmpty() || samples.getLast().xp() != xp) {
            samples.addLast(new Sample(now, xp, paired));
        }
        visible = true;
        remaining = progress.total() - xp;
        double completion = 100.0 * xp / progress.total();
        current.set(xp);
        needed.set(progress.total());
        left.set(remaining);
        percent.set(completion);
        estimate(now, arrival);
    }

    private long updateKills(long now) {
        if (!bar.kills() && settings.get(SlayerTracker.KILLS_BY_MOB)) {
            SlayerKillXp.Result result = mobs.estimates(now, boss, remaining, bar.total());
            if (result.list().isEmpty()) {
                byMob.clear();
            } else {
                byMob.set(result.list());
            }
            SlayerKillXp.Estimate selected = result.target();
            if (selected != null) {
                target.set(selected.name());
                targetXp.set(selected.xp());
                targetLeft.set(selected.left());
                perKill.set(selected.xp());
                targetCount = selected.left();
                kills.set(targetCount);
                return targetCount;
            }
        } else {
            byMob.clear();
        }
        clearTarget();
        double step = bar.kills() ? 1 : steps.get(boss).getAverage();
        long count = -1;
        if (step > 0) {
            count = (long) Math.ceil(remaining / step);
            perKill.set(step);
            kills.set(count);
        } else {
            perKill.clear();
            kills.clear();
        }
        return count;
    }

    private void estimate(long now) {
        estimate(now, false);
    }

    private void estimate(long now, boolean arrival) {
        long count = updateKills(now);
        long seconds = updateEta(now);
        double completion = 100.0 * bar.current() / bar.total();
        if (warned || remaining == 0) {
            return;
        }
        boolean nearKills = count > 0 && count <= settings.get(SlayerTracker.SPAWN_SOON_KILLS);
        boolean nearTime = seconds > 0 && seconds <= settings.get(SlayerTracker.SPAWN_SOON_SECONDS);
        if (nearKills || nearTime || completion >= settings.get(SlayerTracker.SPAWN_SOON_PERCENT)) {
            warned = true;
            warning.boss = boss;
            warning.xp = bar.current();
            if (arrival) {
                return;
            }
            triggers.fire(Id.of("slayer.spawn_soon"), Map.of("boss", boss, "percent", completion,
                    "xp_left", remaining, "kills_left", count, "eta_seconds", seconds));
            if (!settings.get(SlayerTracker.SPAWN_SOON)) {
                return;
            }
            String title = nearTime && !nearKills ? "Boss in ~" + seconds + "s"
                    : count > 0 ? "Boss in " + killsLabel(count) : "Boss soon (" + (int) completion + "%)";
            alerts.line(title, 3);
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
        if (targetCount >= 0) {
            // One kill per step unless a matched burst provided an exact count.
            long hits = 0;
            for (Sample sample : samples) {
                if (sample != samples.getFirst()) {
                    hits += sample.step() == null ? 1 : sample.step().count();
                }
            }
            seconds = (long) Math.ceil(targetCount * (double) elapsed / (1000.0 * hits));
        }
        eta.set(seconds);
        return seconds;
    }

    static String killsLabel(long count) {
        return "~" + count + (count == 1 ? " kill" : " kills");
    }
}
