package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.alert.SoundChoice;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.ScreenEffects;
import io.github.maltenn.skyblockultimate.api.render.ScreenEffects.Drift;
import io.github.maltenn.skyblockultimate.api.render.ScreenEffects.Glow;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;

@RegisterFeature(id = "garden.fever_fx", enabledByDefault = false, islands = {"garden"})
public final class FeverEffects implements Feature {
    private static final String PREFIX = "garden.fever_fx.";
    public static final Setting<Boolean> GLOW = Setting.toggle(PREFIX + "glow", true);
    public static final Setting<Long> STRENGTH = Setting.wholeNumber(PREFIX + "strength", 25, 5, 60).onlyIf(GLOW);
    public static final Setting<Boolean> CROPS = Setting.toggle(PREFIX + "crops", true);
    public static final Setting<Long> AMOUNT = Setting.wholeNumber(PREFIX + "amount", 12, 4, 24).onlyIf(CROPS);
    public static final Setting<String> SOUND = Setting.text(PREFIX + "sound", "game:minecraft:block.amethyst_block.chime 50%");
    static final ValueKey<Boolean> ACTIVE = ValueKey.of("garden.fever_fx_active", Boolean.class);
    static final ValueKey<Boolean> AVAILABLE = ValueKey.of("garden.fever_fx_available", Boolean.class);

    private Settings settings;
    private Values values;
    private Alerts alerts;
    private InstantSource clock;
    private ScreenEffects effects;
    private ScreenEffects.Handle handle;
    private ValuePublisher<Boolean> active, available;
    private boolean running, visible, ready;
    private int percent;
    private long driftUntil;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        alerts = context.service(Alerts.class);
        clock = context.service(InstantSource.class);
        effects = context.service(ScreenEffects.class);
        handle = context.own(effects.glow());
        active = context.own(values.publish(ACTIVE));
        available = context.own(values.publish(AVAILABLE));
        active.set(false);
        ready = effects.available();
        available.set(ready);
        settings.get(CROPS);
        settings.get(AMOUNT);
        settings.get(SOUND);
        context.own(settings.onChange(GLOW, _ -> refresh()));
        context.own(settings.onChange(STRENGTH, _ -> refresh()));
        context.own(values.observe(CropFever.ACTIVE, state -> {
            if (!state.orElse(false)) stop();
        }));
        context.own(values.observe(CropFever.SECONDS_LEFT, left -> {
            if (left.orElse(0L) <= 0) stop();
        }));
        context.own(context.service(Triggers.class).listen(Id.of("garden.fever_start"), _ -> start()));
        context.scheduler().every(10, this::refresh);
        context.own(this::stop);
    }

    private void start() {
        if (!values.get(CropFever.ACTIVE).orElse(false) || values.get(CropFever.SECONDS_LEFT).orElse(0L) <= 0) return;
        if (running) effects.clear();
        running = true;
        driftUntil = 0;
        if (settings.get(CROPS)) {
            String icon = values.get(FarmingRate.CROP_ICON).filter(s -> !s.isBlank())
                    .orElse("minecraft:glistering_melon_slice");
            effects.drift(new Drift(icon, settings.get(AMOUNT).intValue(), 3));
            driftUntil = clock.millis() + 3000;
        }
        refresh();
        SoundChoice.parse(settings.get(SOUND)).filter(s -> s.kind() != SoundChoice.Kind.NONE).ifPresent(alerts::play);
    }

    private void refresh() {
        boolean supported = effects.available();
        if (ready != supported) {
            ready = supported;
            available.set(ready);
        }
        if (!running) return;
        long left = values.get(CropFever.SECONDS_LEFT).orElse(0L);
        update(settings.get(GLOW) ? FeverGlow.percent(left, settings.get(STRENGTH).intValue()) : 0);
    }

    private void update(int next) {
        if (percent != next) {
            percent = next;
            handle.set(next == 0 ? Glow.NONE : new Glow(Tone.ACCENT, next));
        }
        boolean showing = ready && (percent > 0 || driftUntil > clock.millis());
        if (visible != showing) {
            visible = showing;
            active.set(showing);
        }
    }

    private void stop() {
        if (!running) return;
        running = false;
        driftUntil = 0;
        effects.clear();
        update(0);
    }
}
