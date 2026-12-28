package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Stats;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * What {@link FishingClutter} hides, in numbers, and what that gains in FPS. The card, the values and the events keep the
 * ids they had as the feature "performance.fishing": a player's places, widgets and rules name them.
 */
final class ClutterCard {
    private static final String ID = "performance.fishing";
    static final ValueKey<Boolean> ACTIVE = ValueKey.of(ID + "_active", Boolean.class);
    static final ValueKey<String> REASON = ValueKey.of(ID + "_reason", String.class);
    static final ValueKey<Long> HOOKS_NEAR = ValueKey.of(ID + "_hooks_near", Long.class);
    static final ValueKey<Long> HOOKS_HIDDEN = ValueKey.of(ID + "_hooks_hidden", Long.class);
    static final ValueKey<Long> PARTICLES = ValueKey.of(ID + "_particles_per_second", Long.class);
    static final ValueKey<Long> SOUNDS_THINNED = ValueKey.of(ID + "_sounds_thinned", Long.class);
    static final ValueKey<Long> FPS_ON = ValueKey.of(ID + "_fps_on", Long.class);
    static final ValueKey<Long> FPS_OFF = ValueKey.of(ID + "_fps_off", Long.class);
    static final ValueKey<Long> FPS_GAIN = ValueKey.of(ID + "_fps_gain", Long.class);
    static final ValueKey<Boolean> AVAILABLE = ValueKey.of(ID + "_available", Boolean.class);

    private final SavingsMeter meter = new SavingsMeter();
    private final Settings settings;
    private final Triggers triggers;
    private final ValuePublisher<Boolean> active, available;
    private final ValuePublisher<String> reason;
    private final ValuePublisher<Long> hooksNear, hooksHidden, particles, sounds, fpsOn, fpsOff, fpsGain;
    private Instant since;

    ClutterCard(FeatureContext context) {
        settings = context.service(Settings.class);
        triggers = context.service(Triggers.class);
        var values = context.service(Values.class);
        active = context.own(values.publish(ACTIVE));
        reason = context.own(values.publish(REASON));
        hooksNear = context.own(values.publish(HOOKS_NEAR));
        hooksHidden = context.own(values.publish(HOOKS_HIDDEN));
        particles = context.own(values.publish(PARTICLES));
        sounds = context.own(values.publish(SOUNDS_THINNED));
        fpsOn = context.own(values.publish(FPS_ON));
        fpsOff = context.own(values.publish(FPS_OFF));
        fpsGain = context.own(values.publish(FPS_GAIN));
        available = context.own(values.publish(AVAILABLE));
        context.own(context.service(Hud.class).add(widget()));
    }

    /** The comparison hides and shows by turns, whatever the switch says. Empty while none runs. */
    java.util.Optional<Boolean> trial() {
        return meter.measuring() ? java.util.Optional.of(meter.filtering()) : java.util.Optional.empty();
    }

    /** Every ten ticks, before the limits are decided. */
    void sample(Instant now, Stats stats) {
        meter.sample(now, stats);
        var result = meter.measure(now, stats, settings.get(FishingClutter.MEASURE), settings.get(FishingClutter.CROWD));
        hooksNear.set((long) stats.otherHooksNear());
        hooksHidden.set((long) stats.otherHooksHidden());
        particles.set(meter.rate());
        sounds.set(meter.sounds());
        available.set(stats.available());
        if (result == null) return;
        fpsOn.set(result.on());
        fpsOff.set(result.off());
        fpsGain.set(result.gain());
        settings.set(FishingClutter.MEASURE, false);
        triggers.fire(Id.of(ID + "_measured"), Map.of("fps_on", result.on(), "fps_off", result.off(),
                "gain", result.gain(), "hooks", (long) stats.otherHooksNear()));
    }

    void show(boolean hiding, String why) {
        active.set(hiding);
        reason.set(meter.measuring() ? "measuring" : why);
    }

    void started(Instant now, String why, int near) {
        since = now;
        meter.takePeak();
        triggers.fire(Id.of(ID + "_on"), Map.of("reason", why, "hooks", (long) near));
    }

    void ended(Instant now) {
        triggers.fire(Id.of(ID + "_off"), Map.of("seconds", Duration.between(since, now).toSeconds(),
                "hidden_peak", (long) meter.takePeak()));
    }

    static HudWidget widget() {
        return HudWidget.builder(ID).name("Less clutter while fishing").settings("fishing.clutter")
                .placement(Placement.screen(Anchor.TOP_RIGHT, -4, 60)).hiddenByDefault().show(Show.WHEN_ACTIVE)
                .happening(v -> v.get(ACTIVE).orElse(false)).activity(HOOKS_HIDDEN, PARTICLES)
                .preview(ACTIVE, true).preview(REASON, "crowded").preview(AVAILABLE, true)
                .preview(HOOKS_NEAR, 14L).preview(HOOKS_HIDDEN, 12L).preview(PARTICLES, 380L)
                .preview(SOUNDS_THINNED, 41L).preview(FPS_ON, 92L).preview(FPS_OFF, 71L).preview(FPS_GAIN, 30L)
                .content(ClutterCard::content).build();
    }

    static Element content(ValueReader v) {
        List<Element> rows = new ArrayList<>();
        rows.add(Ui.row("Bobbers", v.get(HOOKS_HIDDEN).orElse(0L) + " of " + v.get(HOOKS_NEAR).orElse(0L) + " hidden"));
        rows.add(Ui.row("Particles", v.get(PARTICLES).orElse(0L) + " hidden a second"));
        v.get(SOUNDS_THINNED).filter(n -> n > 0).ifPresent(n -> rows.add(Ui.row("Splash sounds", n + " muted")));
        v.get(FPS_GAIN).ifPresent(gain -> rows.add(Ui.row("FPS", v.get(FPS_OFF).orElse(0L) + " → "
                + v.get(FPS_ON).orElse(0L) + " · " + (gain >= 0 ? "+" : "−") + Math.abs(gain) + "%",
                gain >= 10 ? Tone.SUCCESS : gain >= 0 ? Tone.NEUTRAL : Tone.WARNING)));
        if (!v.get(AVAILABLE).orElse(false)) {
            rows.add(Ui.row("Not working", "See /sbu status", Tone.WARNING));
        }
        return Ui.card(Ui.header("Crowded fishing spot", Ui.chip(switch (v.get(REASON).orElse("off")) {
            case "crowded" -> "Crowd";
            case "fishing" -> "While you fish";
            case "always" -> "Always on";
            case "measuring" -> "Measuring";
            default -> "Waiting";
        }, Tone.INFO)), rows);
    }
}
