package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.SmoothSwaps;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.Locale;

@RegisterFeature(id = "items.smooth_swap", enabledByDefault = false)
public final class SmoothSwap implements Feature {
    public static final Setting<Long> DURATION = Setting.wholeNumber("items.smooth_swap.duration", 120,
            SmoothSwaps.MIN, SmoothSwaps.MAX);
    public static final Setting<String> CURVE = Setting.choice("items.smooth_swap.curve",
            "glide", "glide", "soft", "even", "spring");
    private static final Setting<Boolean> REDUCED = Setting.toggle("appearance.style.reduce_motion", false);
    static final ValueKey<Boolean> AVAILABLE = ValueKey.of("items.smooth_swap_available", Boolean.class);

    @Override
    public void activate(FeatureContext context) {
        var settings = context.service(Settings.class);
        var service = context.service(SmoothSwaps.class);
        var handle = context.own(service.show(duration(settings)));
        context.own(settings.onChange(DURATION, ignored -> handle.set(duration(settings))));
        handle.curve(curve(settings.get(CURVE)));
        context.own(settings.onChange(CURVE, value -> handle.curve(curve(value))));
        context.own(settings.onChange(REDUCED, ignored -> handle.set(duration(settings))));
        var values = context.service(Values.class);
        var status = context.own(values.publish(AVAILABLE));
        status.set(service.available());
        context.scheduler().every(20, () -> {
            boolean ready = service.available();
            if (values.get(AVAILABLE).orElse(!ready) != ready) status.set(ready);
        });
    }

    private static SmoothSwaps.Curve curve(String value) {
        return SmoothSwaps.Curve.valueOf(value.toUpperCase(Locale.ROOT));
    }

    private static int duration(Settings settings) {
        return settings.get(REDUCED) ? 0 : settings.get(DURATION).intValue();
    }
}
