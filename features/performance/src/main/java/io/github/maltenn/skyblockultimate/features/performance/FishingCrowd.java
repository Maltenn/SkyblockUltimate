package io.github.maltenn.skyblockultimate.features.performance;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Limits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Stats;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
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
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RegisterFeature(id = "performance.fishing", enabledByDefault = false)
public final class FishingCrowd implements Feature {
    private static final String PREFIX = "performance.fishing.";
    public static final Setting<String> WHEN = Setting.choice(PREFIX + "when",
            "auto", "auto", "fishing", "always");
    public static final Setting<Long> CROWD = Setting.wholeNumber(PREFIX + "crowd", 4, 1, 40);
    public static final Setting<Long> CROWD_FISHING = Setting.wholeNumber(PREFIX + "crowd_fishing", 1, 1, 40);
    public static final Setting<Long> LINGER_SECONDS = Setting.wholeNumber(PREFIX + "linger_seconds", 20, 0, 120);
    public static final Setting<Boolean> BOBBERS = Setting.toggle(PREFIX + "bobbers", true);
    public static final Setting<Boolean> CHUM = Setting.toggle(PREFIX + "chum", true);
    public static final Setting<String> KEEP_PLAYERS = Setting.text(PREFIX + "keep_players", "");
    public static final Setting<Long> HOOK_PARTICLE_RADIUS = Setting.wholeNumber(PREFIX + "hook_particle_radius", 2, 0, 6);
    public static final Setting<String> PARTICLE_IDS = Setting.text(PREFIX + "particle_ids",
            "minecraft:fishing,minecraft:splash,minecraft:bubble,minecraft:bubble_pop");
    public static final Setting<Boolean> MEASURE = Setting.toggle(PREFIX + "measure", false);

    static final ValueKey<Boolean> ACTIVE = ValueKey.of("performance.fishing_active", Boolean.class);
    static final ValueKey<String> REASON = ValueKey.of("performance.fishing_reason", String.class);
    static final ValueKey<Long> HOOKS_NEAR = ValueKey.of("performance.fishing_hooks_near", Long.class);
    static final ValueKey<Long> HOOKS_HIDDEN = ValueKey.of("performance.fishing_hooks_hidden", Long.class);
    static final ValueKey<Long> PARTICLES = ValueKey.of("performance.fishing_particles_per_second", Long.class);
    static final ValueKey<Long> SOUNDS_THINNED = ValueKey.of("performance.fishing_sounds_thinned", Long.class);
    static final ValueKey<Long> FPS_ON = ValueKey.of("performance.fishing_fps_on", Long.class);
    static final ValueKey<Long> FPS_OFF = ValueKey.of("performance.fishing_fps_off", Long.class);
    static final ValueKey<Long> FPS_GAIN = ValueKey.of("performance.fishing_fps_gain", Long.class);
    static final ValueKey<Boolean> AVAILABLE = ValueKey.of("performance.fishing_available", Boolean.class);

    private final CrowdGate gate = new CrowdGate();
    private final SavingsMeter meter = new SavingsMeter();
    private Instant since;
    private Settings settings;
    private Values values;
    private Triggers triggers;
    private RenderLimits.Handle handle;
    private Limits configured;
    private Limits applied = CrowdLimits.watching();
    private ValuePublisher<Boolean> active;
    private ValuePublisher<String> reason;
    private ValuePublisher<Long> hooksNear;
    private ValuePublisher<Long> hooksHidden;
    private ValuePublisher<Long> particlesPerSecond;
    private ValuePublisher<Long> soundsThinned;
    private ValuePublisher<Long> fpsOn;
    private ValuePublisher<Long> fpsOff;
    private ValuePublisher<Long> fpsGain;
    private ValuePublisher<Boolean> available;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        triggers = context.service(Triggers.class);
        InstantSource clock = context.service(InstantSource.class);
        RenderLimits render = context.service(RenderLimits.class);
        handle = context.own(render.apply(applied));
        active = context.own(values.publish(ACTIVE));
        reason = context.own(values.publish(REASON));
        hooksNear = context.own(values.publish(HOOKS_NEAR));
        hooksHidden = context.own(values.publish(HOOKS_HIDDEN));
        particlesPerSecond = context.own(values.publish(PARTICLES));
        soundsThinned = context.own(values.publish(SOUNDS_THINNED));
        fpsOn = context.own(values.publish(FPS_ON));
        fpsOff = context.own(values.publish(FPS_OFF));
        fpsGain = context.own(values.publish(FPS_GAIN));
        available = context.own(values.publish(AVAILABLE));
        configured = CrowdLimits.on(settings);
        for (Setting<?> setting : List.of(BOBBERS, CHUM, KEEP_PLAYERS, HOOK_PARTICLE_RADIUS, PARTICLE_IDS)) {
            context.own(settings.onChange(setting, ignored -> configured = CrowdLimits.on(settings)));
        }
        context.own(context.service(Hud.class).add(widget()));
        context.scheduler().every(10, () -> check(clock.instant(), render.stats()));
    }

    private void check(Instant now, Stats stats) {
        int near = stats.otherHooksNear();
        long threshold = settings.get(CROWD);
        boolean wasOn = gate.active();
        String why = gate.update(now, near, values.get(SkyblockValues.BOBBER_TENTHS).isPresent(),
                settings.get(WHEN), threshold, settings.get(CROWD_FISHING), settings.get(LINGER_SECONDS));
        if (!wasOn) {
            meter.takePeak();
        }
        meter.sample(now, stats);
        var result = meter.measure(now, stats, settings.get(MEASURE), threshold);
        boolean filtering = meter.measuring() ? meter.filtering() : gate.active();
        Limits next = filtering ? configured : CrowdLimits.watching();
        if (next != applied) {
            handle.set(next);
            applied = next;
        }
        active.set(filtering);
        reason.set(meter.measuring() ? "measuring" : why);
        hooksNear.set((long) near);
        hooksHidden.set((long) stats.otherHooksHidden());
        particlesPerSecond.set(meter.rate());
        soundsThinned.set(meter.sounds());
        available.set(stats.available());

        if (!wasOn && gate.active()) {
            since = now;
            triggers.fire(Id.of("performance.fishing_on"), Map.of("reason", why, "hooks", (long) near));
        } else if (wasOn && !gate.active()) {
            triggers.fire(Id.of("performance.fishing_off"), Map.of("seconds", Duration.between(since, now).toSeconds(),
                    "hidden_peak", (long) meter.takePeak()));
        }
        if (result != null) {
            fpsOn.set(result.on());
            fpsOff.set(result.off());
            fpsGain.set(result.gain());
            settings.set(MEASURE, false);
            triggers.fire(Id.of("performance.fishing_measured"), Map.of("fps_on", result.on(), "fps_off", result.off(),
                    "gain", result.gain(), "hooks", (long) near));
        }
    }

    static HudWidget widget() {
        return HudWidget.builder("performance.fishing").name("Hide bobbers in crowds").settings("performance.fishing")
                .placement(Placement.screen(Anchor.TOP_RIGHT, -4, 60)).hiddenByDefault().show(Show.WHEN_ACTIVE)
                .happening(v -> v.get(ACTIVE).orElse(false)).activity(HOOKS_HIDDEN, PARTICLES)
                .preview(ACTIVE, true).preview(REASON, "crowded").preview(AVAILABLE, true)
                .preview(HOOKS_NEAR, 14L).preview(HOOKS_HIDDEN, 12L).preview(PARTICLES, 380L)
                .preview(SOUNDS_THINNED, 41L).preview(FPS_ON, 92L).preview(FPS_OFF, 71L).preview(FPS_GAIN, 30L)
                .content(FishingCrowd::content).build();
    }

    static Element content(ValueReader v) {
        String why = v.get(REASON).orElse("off");
        List<Element> rows = new ArrayList<>();
        rows.add(Ui.row("Bobbers", v.get(HOOKS_HIDDEN).orElse(0L) + " hidden · " + v.get(HOOKS_NEAR).orElse(0L) + " near"));
        rows.add(Ui.row("Particles", v.get(PARTICLES).orElse(0L) + " hidden a second"));
        v.get(SOUNDS_THINNED).filter(n -> n > 0).ifPresent(n -> rows.add(Ui.row("Splash sounds", n + " muted")));
        v.get(FPS_GAIN).ifPresent(gain -> rows.add(Ui.row("FPS", v.get(FPS_ON).orElse(0L) + " now · "
                + v.get(FPS_OFF).orElse(0L) + " before · " + (gain >= 0 ? "+" : "") + gain + "%",
                gain >= 10 ? Tone.SUCCESS : gain >= 0 ? Tone.NEUTRAL : Tone.WARNING)));
        if (why.equals("measuring")) {
            rows.add(Ui.hint("Measuring…"));
        }
        if (!v.get(AVAILABLE).orElse(false)) {
            rows.add(Ui.row("Not working", "See /sbu status", Tone.WARNING));
        }
        return Ui.card(Ui.header("Crowded fishing spot", Ui.chip(switch (why) {
            case "crowded" -> "Crowd";
            case "fishing" -> "While you fish";
            case "always" -> "Always on";
            case "measuring" -> "Measuring";
            default -> "Waiting for a crowd";
        }, Tone.INFO)), rows);
    }
}
