package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** One notification per cast. Only actual bites start the reaction clock. */
@RegisterFeature(id = "fishing.bite")
public final class BiteAlert implements Feature {
    public static final Setting<Boolean> TITLE = Setting.toggle("fishing.bite.title", false);
    public static final Setting<String> TITLE_TEXT = Setting.text("fishing.bite.title_text", "!!!").onlyIf(TITLE);
    public static final Setting<String> SOUND = Setting.choice("fishing.bite.sound", "ping",
            "ping", "level_up", "bell", "rare", "warning", "none");
    public static final Setting<String> LAVA_SOUND = Setting.choice("fishing.bite.lava_sound", "same",
            "same", "ping", "level_up", "bell", "rare", "warning", "none");
    public static final Setting<Long> EARLY_TENTHS = Setting.wholeNumber("fishing.bite.early_tenths", 0, 0, 10);
    public static final Setting<Boolean> HIDE_MARKER = Setting.toggle("fishing.bite.hide_marker", false);
    public static final Setting<Boolean> STATS = Setting.toggle("fishing.bite.stats", true);

    public static final ValueKey<Long> WAIT = ValueKey.of("fishing.bite_wait_tenths", Long.class);
    public static final ValueKey<Long> WAIT_AVG = ValueKey.of("fishing.bite_wait_avg_tenths", Long.class);
    public static final ValueKey<Long> REACTION = ValueKey.of("fishing.reaction_ms", Long.class);
    public static final ValueKey<Long> REACTION_AVG = ValueKey.of("fishing.reaction_avg_ms", Long.class);
    public static final ValueKey<Long> BEST = ValueKey.of("fishing.reaction_best_ms", Long.class);
    public static final ValueKey<Long> BITES = ValueKey.of("fishing.bites_session", Long.class);
    public static final ValueKey<Long> MISSED = ValueKey.of("fishing.bites_missed", Long.class);
    static final ValueKey<Boolean> SHOW_STATS = ValueKey.of("fishing.show_reaction", Boolean.class);

    private static final RenderLimits.Limits HIDE = new RenderLimits.Limits(
            false, 0, 0, List.of(), 0, 0, false, Set.of(), 100, true);
    private static final long MAX_REACTION = 3000;
    private Settings settings;
    private InstantSource clock;
    private Alerts alerts;
    private Triggers triggers;
    private Tracker tracker;
    private RenderLimits.Handle hiding;
    private ValuePublisher<Long> wait, waitAvg, reaction, reactionAvg, best, bites, missed;
    private static final Setting<Boolean> ENABLED = Setting.toggle("fishing.bite.enabled", true);

    /** This session's numbers. Every island change restarts the feature, so they live outside. */
    private static final class Session {
        private long bites, missed, totalWait, reactions, totalReaction;
        private long wait = -1, reaction = -1;
    }
    private static final AcrossWarps<Session> SESSION = new AcrossWarps<>(Session::new);
    private Session stats;
    private String liquid;
    private boolean alerted;
    private boolean biting;
    private long biteAt;
    private Long missDue;

    @Override
    public void activate(FeatureContext context) {
        Values values = context.service(Values.class);
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        tracker = context.service(Trackers.class).tracker(Id.of("fishing_bites"));
        wait = context.own(values.publish(WAIT));
        waitAvg = context.own(values.publish(WAIT_AVG));
        reaction = context.own(values.publish(REACTION));
        reactionAvg = context.own(values.publish(REACTION_AVG));
        best = context.own(values.publish(BEST));
        bites = context.own(values.publish(BITES));
        missed = context.own(values.publish(MISSED));
        context.own(() -> {
            if (!settings.get(ENABLED)) SESSION.forget(values);
        });
        session(SESSION.of(values));
        publishBest();
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            id.ifPresent(profile -> session(SESSION.of(values, profile)));
            publishBest();
        }));

        context.own(context.service(Hud.class).add(timer()));
        // The card rebuilds on value changes, including a stats toggle between casts.
        var show = context.own(values.publish(SHOW_STATS));
        show.set(settings.get(STATS));
        context.own(settings.onChange(STATS, show::set));
        RenderLimits limits = context.service(RenderLimits.class);
        context.own(this::stopHiding);
        context.own(settings.onChange(HIDE_MARKER, enabled -> updateHiding(limits)));
        context.own(settings.onChange(TITLE, enabled -> updateHiding(limits)));
        context.own(settings.onChange(SOUND, sound -> updateHiding(limits)));
        updateHiding(limits);

        liquid = values.get(SkyblockValues.BOBBER_LIQUID).orElse("water");
        context.own(values.observe(SkyblockValues.BOBBER_LIQUID, next -> liquid = next.orElse("water")));
        context.own(values.observe(SkyblockValues.BOBBER_TENTHS, this::bobber));
        context.own(values.observe(SkyblockValues.BITE_COUNTDOWN_TENTHS, time -> {
            if (time.isPresent() && time.get() > 0 && time.get() <= settings.get(EARLY_TENTHS)
                    && values.get(SkyblockValues.BOBBER_TENTHS).isPresent()) {
                alert();
            }
        }));
        context.own(values.observe(SkyblockValues.BITE, active -> {
            Optional<Long> elapsed = values.get(SkyblockValues.BOBBER_TENTHS);
            if (elapsed.isPresent()) {
                marker(active.orElse(false), elapsed.get());
            }
        }));
    }

    /** How long until the fish bites, or how long the bobber is out while Hypixel shows no countdown. */
    private static HudWidget timer() {
        return HudWidget.builder("fishing.bite").hiddenByDefault().name("hud.fishing.bite")
                .placement(Placement.below(Id.of("fishing.air"), 4)).show(Show.WHEN_ACTIVE)
                .happening(v -> v.get(SkyblockValues.BOBBER_TENTHS).isPresent())
                .activity(SkyblockValues.BOBBER_TENTHS).content(v -> {
                    Element line = line(v);
                    return line == Element.EMPTY ? line : Ui.card("Bite timer", line);
                })
                .preview(SkyblockValues.BOBBER_TENTHS, 123L).preview(SkyblockValues.BITE_COUNTDOWN_TENTHS, 14L)
                .build();
    }

    static Element line(ValueReader values) {
        if (values.get(SkyblockValues.BITE).orElse(false)) return Ui.row("Bite", "Reel in", Tone.SUCCESS);
        var left = values.get(SkyblockValues.BITE_COUNTDOWN_TENTHS);
        if (left.isPresent()) return Ui.keyRow("Bite in", tenths(left.get()));
        return values.get(SkyblockValues.BOBBER_TENTHS).map(out -> Ui.keyRow("Bobber out", tenths(out)))
                .orElse(Element.EMPTY);
    }

    private static String tenths(long time) {
        return time / 10 + "." + time % 10 + "s";
    }

    private void session(Session next) {
        stats = next;
        bites.set(next.bites);
        missed.set(next.missed);
        show(wait, next.wait);
        show(waitAvg, next.bites == 0 ? -1 : Math.round((double) next.totalWait / next.bites));
        show(reaction, next.reaction);
        show(reactionAvg, next.reactions == 0 ? -1 : Math.round((double) next.totalReaction / next.reactions));
    }

    private static void show(ValuePublisher<Long> publisher, long number) {
        if (number < 0) publisher.clear();
        else publisher.set(number);
    }

    private void updateHiding(RenderLimits limits) {
        if (!settings.get(HIDE_MARKER) || (!settings.get(TITLE) && settings.get(SOUND).equals("none"))) {
            stopHiding();
        } else if (hiding == null) {
            hiding = limits.apply(HIDE);
        }
    }

    private void stopHiding() {
        if (hiding != null) {
            hiding.close();
            hiding = null;
        }
    }

    private void alert() {
        if (alerted) {
            return;
        }
        alerted = true;
        if (settings.get(TITLE)) {
            String text = settings.get(TITLE_TEXT).strip();
            int length = Math.min(24, text.codePointCount(0, text.length()));
            alerts.title(text.isEmpty() ? "!!!" : text.substring(0, text.offsetByCodePoints(0, length)), 1);
        }
        String sound = liquid.equals("lava") ? settings.get(LAVA_SOUND) : "same";
        if (sound.equals("same")) {
            sound = settings.get(SOUND);
        }
        if (!sound.equals("none")) {
            alerts.sound(Alerts.Sound.valueOf(sound.toUpperCase(Locale.ROOT)));
        }
    }

    private void marker(boolean active, long elapsed) {
        if (active == biting) {
            return;
        }
        long now = clock.millis();
        biting = active;
        if (!active) {
            missDue = now + 500;
            return;
        }
        checkMiss(now);
        missDue = null;
        biteAt = now;
        alert();
        stats.wait = elapsed;
        stats.totalWait += elapsed;
        stats.bites++;
        session(stats);
        triggers.fire(Id.of("fishing.bite"), Map.of("liquid", liquid, "wait_tenths", elapsed));
    }

    private void checkMiss(long now) {
        if (missDue != null && now >= missDue) {
            missDue = null;
            missed.set(++stats.missed);
            triggers.fire(Id.of("fishing.bite_missed"), Map.of("liquid", liquid));
        }
    }

    private void bobber(Optional<Long> elapsed) {
        long now = clock.millis();
        checkMiss(now);
        if (elapsed.isPresent()) {
            return;
        }
        // FishingWatch clears the bobber first, while liquid and bite are still known.
        if (biting) {
            reel(Math.max(0, now - biteAt));
        }
        alerted = false;
        biting = false;
        missDue = null;
    }

    private void reel(long ms) {
        stats.reaction = ms;
        if (ms <= MAX_REACTION) {
            stats.totalReaction += ms;
            stats.reactions++;
        }
        session(stats);
        if (ms <= MAX_REACTION) {
            if (ms < savedBest()) {
                tracker.setLabel("best", Long.toString(ms));
            }
            publishBest();
        }
        triggers.fire(Id.of("fishing.reeled"), Map.of("liquid", liquid, "reaction_ms", ms));
    }

    private long savedBest() {
        try {
            long value = Long.parseLong(tracker.label("best").orElse("-1"));
            return value >= 0 && value <= MAX_REACTION ? value : Long.MAX_VALUE;
        } catch (NumberFormatException ignored) {
            return Long.MAX_VALUE;
        }
    }

    private void publishBest() {
        long value = savedBest();
        if (value == Long.MAX_VALUE) {
            best.clear();
        } else {
            best.set(value);
        }
    }
}
